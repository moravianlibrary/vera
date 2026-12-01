import { beforeAll, describe, expect, it, setDefaultTimeout } from "bun:test";
import { existsSync, readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { endpointOf } from "./endpoints";
import { normalizeInstants } from "./instants";
import { knownGapCall, knownGaps } from "./known-gaps";
import { matchRecorded, tokenBindings } from "./matching";
import { mediaTypeOf, type Recording, type RecordingCall, recordingSchema } from "./recording";
import { selectScenario } from "./selection";

// A scenario is a run of API calls; the longest take several seconds against a backend just started.
setDefaultTimeout(30_000);

const baseUrl = process.env.VERA_API_URL?.replace(/\/$/, "");
if (baseUrl === undefined) throw new Error("Set VERA_API_URL, or run make replay");

const endpointResponse = await fetch(`${baseUrl}/_engine/endpoints`);
const servedEndpoints =
  endpointResponse.status === 404
    ? undefined
    : endpointResponse.ok
      ? ((await endpointResponse.json()) as string[])
      : (() => {
          throw new Error(`GET /_engine/endpoints returned ${endpointResponse.status}`);
        })();
if (
  servedEndpoints !== undefined &&
  (!Array.isArray(servedEndpoints) ||
    !servedEndpoints.every((endpoint) => typeof endpoint === "string"))
) {
  throw new Error("GET /_engine/endpoints did not return an array of endpoint names");
}

const files = readdirSync(join(import.meta.dir, "../recordings"))
  .filter((file) => file.endsWith(".json"))
  .sort();
const recordings = files.map((file) => ({
  file,
  recording: recordingSchema.parse(
    JSON.parse(readFileSync(join(import.meta.dir, "../recordings", file), "utf8")),
  ) as Recording,
}));

function knownGap(file: string, scenario: Recording["scenarios"][number]) {
  return knownGaps.find(
    (gap) => gap.recording === file && gap.scenario === scenario.name && gap.calls === undefined,
  );
}

async function postJson(path: string, body: unknown) {
  return fetch(`${baseUrl}${path}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  });
}

async function sendCall(
  call: RecordingCall,
  sessionCookies: Map<string, string>,
): Promise<Response> {
  const headers = new Headers();
  if (call.as !== undefined) {
    let token = sessionCookies.get(call.as);
    if (token === undefined) {
      const opened = await postJson("/_engine/sessions", { userId: call.as });
      if (opened.status === 200) {
        const cookie = opened.headers.get("Set-Cookie") ?? "";
        token = /(?:^|,\s*)vera_session=([^;,]*)/.exec(cookie)?.[1];
        if (token !== undefined) sessionCookies.set(call.as, token);
      }
    }
    if (token !== undefined) headers.set("Cookie", `vera_session=${token}`);
  }

  let body: BodyInit | undefined;
  if (call.form !== undefined) {
    const form = new FormData();
    for (const [field, value] of Object.entries(call.form)) {
      if (typeof value === "string") form.append(field, value);
      else {
        const fileName = value.fileName ?? "photo.jpg";
        const packagePath =
          process.env.VERA_REPLAY_PACKAGES === undefined
            ? undefined
            : join(process.env.VERA_REPLAY_PACKAGES, fileName);
        const fileBytes =
          packagePath !== undefined && existsSync(packagePath)
            ? readFileSync(packagePath)
            : new Uint8Array(value.photoBytes);
        form.append(field, new File([fileBytes], fileName));
      }
    }
    body = form;
  } else if (call.requestBody !== undefined) {
    headers.set("Content-Type", "application/json");
    body = JSON.stringify(call.requestBody);
  }

  headers.set("Accept-Language", call.acceptLanguage ?? "en");

  return fetch(`${baseUrl}${call.path}`, { method: call.method, headers, body });
}

async function replay(
  file: string,
  recording: Recording,
  scenario: Recording["scenarios"][number],
) {
  const reset = await postJson("/_engine/reset", { seed: recording.seed, frozen: true });
  expect(reset.status, `${scenario.name}: reset status`).toBe(200);
  const resetAnswer = (await reset.json()) as { now: string };
  const resetTime = new Date(resetAnswer.now).getTime();
  const recordingTime = new Date(recording.moment).getTime();
  if (recordingTime < resetTime)
    throw new Error(
      `${scenario.name}: recording moment ${recording.moment} is earlier than reset now ${resetAnswer.now}`,
    );
  if (recordingTime !== resetTime) {
    const clock = await postJson("/_engine/clock", { at: recording.moment });
    expect(clock.status, `${scenario.name}: set clock`).toBe(200);
  }

  const bindings = tokenBindings();
  const captured = new Map<string, string>();
  const sessionCookies = new Map<string, string>();
  const submission = scenario.calls.find(
    (call) => call.method === "POST" && call.path === "/api/proposals",
  );
  const proposalItems = (
    submission?.requestBody as
      | { items?: Array<{ value?: string; unit?: string | null }> }
      | undefined
  )?.items;
  let submittedBatchId: string | undefined;
  for (const call of scenario.calls) {
    let path = call.path;
    if (path.includes("$NEW_DOCUMENT")) {
      const catalogId = proposalItems?.[0]?.value;
      const unit = proposalItems?.[0]?.unit ?? null;
      if (catalogId === undefined)
        throw new Error(`${scenario.name}: no proposal item for $NEW_DOCUMENT`);
      if (submittedBatchId === undefined)
        throw new Error(`${scenario.name}: no submitted batch for $NEW_DOCUMENT`);
      // Pending proposals appear in requests; approve-now proposals have already moved to documents.
      const requestsPage = await sendCall(
        {
          method: "GET",
          path: `/api/requests?q=${encodeURIComponent(catalogId)}`,
          as: call.as,
          status: 200,
        },
        sessionCookies,
      );
      expect(requestsPage.status, `${scenario.name}: find submitted request`).toBe(200);
      const requestsResult = (await requestsPage.json()) as {
        items?: Array<{
          record?: {
            document?: { id?: string; catalogId?: string; unit?: { value?: string } | null };
            requests?: Array<{ batchId?: string }>;
          };
        }>;
      };
      let documentId = requestsResult.items?.find(
        (item) =>
          item.record?.document?.catalogId === catalogId &&
          (item.record.document.unit?.value ?? null) === unit &&
          item.record.requests?.some((request) => request.batchId === submittedBatchId),
      )?.record?.document?.id;
      if (documentId === undefined) {
        const page = await sendCall(
          {
            method: "GET",
            path: `/api/documents?q=${encodeURIComponent(catalogId)}`,
            as: call.as,
            status: 200,
          },
          sessionCookies,
        );
        expect(page.status, `${scenario.name}: find submitted document`).toBe(200);
        const result = (await page.json()) as {
          items?: Array<{
            document?: { id?: string; catalogId?: string; unit?: { value?: string } | null };
          }>;
        };
        documentId = result.items?.find(
          (item) =>
            item.document?.catalogId === catalogId && (item.document.unit?.value ?? null) === unit,
        )?.document?.id;
      }
      if (documentId === undefined)
        throw new Error(
          `${scenario.name}: submitted document was not in /api/requests or /api/documents`,
        );
      path = path.replace("$NEW_DOCUMENT", encodeURIComponent(documentId));
    }
    path = path.replace(/\$NEW_[A-Z_]+/g, (placeholder) => {
      const id = captured.get(placeholder);
      if (id === undefined) throw new Error(`${scenario.name}: no captured id for ${placeholder}`);
      return encodeURIComponent(id);
    });
    const replaceCaptured = (value: unknown): unknown => {
      if (typeof value === "string")
        return value.replace(/\$NEW_[A-Z_]+/g, (placeholder) => {
          const id = captured.get(placeholder);
          if (id === undefined)
            throw new Error(`${scenario.name}: no captured id for ${placeholder}`);
          return id;
        });
      if (Array.isArray(value)) return value.map(replaceCaptured);
      if (value !== null && typeof value === "object")
        return Object.fromEntries(
          Object.entries(value).map(([key, item]) => [key, replaceCaptured(item)]),
        );
      return value;
    };
    const label = `${scenario.name} ${call.method} ${path}`;
    const response = await sendCall(
      { ...call, path, requestBody: replaceCaptured(call.requestBody) },
      sessionCookies,
    );
    if (call.capture !== undefined) {
      const answer = (await response.clone().json()) as Record<string, unknown>;
      const capturePath =
        call.capture === "$NEW_INTENTION"
          ? ["intention", "id"]
          : call.capture === "$NEW_TEMPLATE"
            ? ["template", "id"]
            : call.capture === "$NEW_PROJECT"
              ? ["row", "project", "id"]
              : ["id"];
      const capturedId = capturePath.reduce<unknown>(
        (value, key) =>
          value !== null && typeof value === "object"
            ? (value as Record<string, unknown>)[key]
            : undefined,
        answer,
      );
      if (typeof capturedId !== "string")
        throw new Error(`${scenario.name}: ${call.capture} response has no id`);
      captured.set(call.capture, capturedId);
    }
    const callGap = knownGapCall(file, scenario.name, call);
    expect(response.status, `${label} status`).toBe(callGap?.status ?? call.status);
    if (callGap !== undefined && process.env.VERA_REPLAY_ALL !== "1") continue;
    if (call.body !== undefined) {
      const answer = await response.json();
      if (call.method === "POST" && call.path === "/api/proposals")
        submittedBatchId = (answer as { batch?: { id?: string } | null }).batch?.id;
      // Each server counts its own due jobs (the backend's hook and watchlist matching too):
      // only that none failed is compared.
      if (call.method === "POST" && call.path === "/_engine/jobs/run") {
        expect((answer as { failed?: number }).failed, `${label} failed jobs`).toBe(
          (call.body as { failed?: number }).failed,
        );
        continue;
      }
      matchRecorded(
        normalizeInstants(call.body),
        normalizeInstants(answer),
        bindings,
        `${label} $`,
      );
    } else if (call.code !== undefined) {
      const answer = (await response.json()) as { code?: string };
      expect(answer.code, `${label} code`).toBe(call.code);
    } else if (call.text !== undefined) {
      expect(mediaTypeOf(response.headers.get("Content-Type")), `${label} content type`).toBe(
        call.contentType,
      );
      expect(await response.text(), `${label} text`).toBe(call.text);
    }
  }
}

// The first reset of a seed builds its database template, which can take longer than a test's
// 5 seconds; a timed-out reset would go on beside the next scenario's and drop its database.
const templateBuildMilliseconds = 120_000;

for (const { file, recording } of recordings) {
  describe(file, () => {
    beforeAll(async () => {
      const reset = await postJson("/_engine/reset", { seed: recording.seed, frozen: true });
      expect(reset.status, `${file}: first reset status`).toBe(200);
    }, templateBuildMilliseconds);

    for (const scenario of recording.scenarios) {
      const gap = knownGap(file, scenario);
      const selection =
        servedEndpoints === undefined || process.env.VERA_REPLAY_ALL === "1"
          ? undefined
          : selectScenario(scenario, servedEndpoints, endpointOf);
      if (process.env.VERA_REPLAY_ALL !== "1" && selection?.kind === "skip") {
        it.skip(`${scenario.name} (${selection.reason})`, () => {});
      } else if (
        process.env.VERA_REPLAY_ALL !== "1" &&
        servedEndpoints === undefined &&
        gap !== undefined
      ) {
        it.skip(`${scenario.name} (known gap: ${gap.reason})`, () => {});
      } else {
        const replayScenario =
          selection?.kind === "run-without-reads"
            ? { ...scenario, calls: selection.calls }
            : scenario;
        const name =
          selection?.kind === "run-without-reads"
            ? `${scenario.name} (without ${selection.omitted.map((call) => `${call.method} ${call.path}: not served`).join(", ")})`
            : scenario.name;
        it(name, async () => replay(file, recording, replayScenario));
      }
    }
  });
}
