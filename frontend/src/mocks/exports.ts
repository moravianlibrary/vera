// The export mock runs the same scoped source checks as the page and leaves a downloadable result.

import { parseDocumentSearchParams } from "@vera/contract/documents";
import type { ExportRequest } from "@vera/contract/exports";
import { newId } from "@vera/contract/ids";
import { queryRequests } from "@vera/contract/queries/requests";
import { parseRequestSearchParams } from "@vera/contract/requests";
import type { Run } from "@vera/contract/tasks";
import { parseRunSearchParams } from "@vera/contract/tasks";
import { parseValidationSearchParams } from "@vera/contract/validations";
import type { Session } from "@vera/domain/entities";
import { knownCatalogRecords } from "@/mocks/catalog";
import { database, mockStore } from "@/mocks/database";
import { audienceOf, findDocumentDetail, queryDocuments } from "@/mocks/documents";
import { findListDetail } from "@/mocks/lists";
import type { Outcome } from "@/mocks/mutations";
import { offeredExportRecords } from "@/mocks/plugin-instances";
import { mockRequestPlugins } from "@/mocks/requests";
import { publicRunOf, queryRuns, startRun } from "@/mocks/tasks";
import { mockNow } from "@/mocks/today";
import { queryValidations } from "@/mocks/validations";

export interface MockRunFile {
  readonly id: string;
  readonly runId: string;
  readonly name: string;
  readonly type: string;
  readonly content: Uint8Array;
}

export function startExport(session: Session, request: ExportRequest): Outcome<Run> {
  const instance = database.pluginInstances.find(
    (row) => row.id === request.profileId && !row.isDeleted,
  );
  const implementation = database.pluginImplementations.find(
    (row) => row.id === instance?.implementationId,
  );
  if (instance === undefined || implementation?.kind !== "ExportProfile" || !instance.isEnabled) {
    return { refusal: { status: 404, message: "No such export profile" } };
  }
  const takes = request.source.kind === "list" ? "listMembers" : request.source.kind;
  if (!offeredExportRecords(instance).includes(takes)) {
    return {
      refusal: {
        status: 422,
        message: `This profile does not export ${takes}`,
        code: "export.profile_kind",
      },
    };
  }
  const params = new URLSearchParams("query" in request.source ? (request.source.query ?? "") : "");
  const ids = "ids" in request.source ? request.source.ids : undefined;
  let records: Array<Record<string, unknown>> = [];
  let count = 0;
  if (request.source.kind === "documents") {
    const page = queryDocuments(
      session,
      parseDocumentSearchParams(params),
      {
        cursor: null,
        limit: 100_000,
      },
      null,
      undefined,
      params.get("sort") ?? (params.get("perspective") === "my" ? "latest" : "urgent"),
    );
    const visible = new Set(page.items.map((row) => row.document.id));
    count =
      ids === undefined || ids.length === 0
        ? page.total
        : ids.filter((id) => visible.has(id) && findDocumentDetail(session, id) !== null).length;
    records = page.items.filter(
      (row) => ids === undefined || ids.length === 0 || ids.includes(row.document.id),
    ) as unknown as Array<Record<string, unknown>>;
  } else if (request.source.kind === "requests") {
    const page = queryRequests(
      mockStore(),
      mockRequestPlugins,
      session,
      parseRequestSearchParams(params),
      { cursor: null, limit: 100_000 },
      null,
      params.get("sort") ?? "oldest",
    );
    const visible = new Set(page.items.map((row) => row.record.document.id));
    count =
      ids === undefined || ids.length === 0
        ? page.total
        : ids.filter((id) => visible.has(id)).length;
    records = page.items
      .filter(
        (row) => ids === undefined || ids.length === 0 || ids.includes(row.record.document.id),
      )
      .map((row) => ({
        document: row.record.document,
        iterations: row.record.iterations,
        requests: row.record.requests,
      }));
  } else if (request.source.kind === "validations") {
    const page = queryValidations(session, parseValidationSearchParams(params), {
      cursor: null,
      limit: 100_000,
    });
    const visible = new Set(page.items.map((row) => row.iteration.id));
    count =
      ids === undefined || ids.length === 0
        ? page.total
        : ids.filter((id) => visible.has(id)).length;
    records = page.items
      .filter((row) => ids === undefined || ids.length === 0 || ids.includes(row.iteration.id))
      .map((row) => ({ document: row.document, iterations: [row.iteration], requests: [] }));
  } else if (request.source.kind === "tasks") {
    const page = queryRuns(session, parseRunSearchParams(params));
    const visible = new Set([...page.running, ...page.finished].map((run) => run.id));
    count =
      ids === undefined || ids.length === 0
        ? visible.size
        : ids.filter((id) => visible.has(id)).length;
    records = [...page.running, ...page.finished].filter(
      (run) => ids === undefined || ids.length === 0 || ids.includes(run.id),
    );
  } else if (request.source.kind === "list") {
    const listId = request.source.listId;
    const detail = findListDetail(session, listId);
    if (detail === null) return { refusal: { status: 404, message: "No such list" } };
    count = detail.members.length;
    records = detail.members.map((member) => ({
      document: member.document,
      iterations: [member.iteration],
      requests: [],
    }));
  } else {
    throw new Error("Unknown export source");
  }
  const heldLimits = database.roles
    .filter((role) => session.roleIds.includes(role.id))
    .map((role) => role.exportRowLimit);
  const limit = heldLimits.includes(null)
    ? null
    : Math.max(0, ...heldLimits.filter((value): value is number => value !== null));
  if (limit !== null && count > limit) {
    return {
      refusal: {
        status: 422,
        message: `Export has ${count} rows; your limit is ${limit}`,
        code: "export.too_large",
      },
    };
  }
  const started = startRun({
    what: { kind: "export", names: instance.names },
    instanceId: instance.id,
    trigger: { kind: "manual", from: startedFrom(request.source) },
    startedBy: session.user.id,
    itemCount: count,
    rerunOf: null,
  });
  const fields = (instance.configuration.fields ?? "")
    .split(",")
    .map((value) => value.trim())
    .filter(Boolean);
  const headings = (instance.configuration.headings ?? "").split(",").map((value) => value.trim());
  const allowed = (field: string) => {
    if (audienceOf(session) === "staff") return true;
    if (field.startsWith("property.")) {
      return (
        database.propertyDefinitions.find((definition) => definition.key === field.slice(9))
          ?.visibility !== "staff"
      );
    }
    return (
      !field.startsWith("iteration.") && field !== "list.number" && field !== "request.askerCount"
    );
  };
  const rows = records
    .slice(0, count)
    .map((record) => fields.map((field) => (allowed(field) ? exportValue(field, record) : "")));
  while (rows.length < count) rows.push(fields.map(() => ""));
  const body = [headings.length ? headings : fields, ...rows]
    .map((row) => row.map((value) => `"${String(value).replaceAll('"', '""')}"`).join(","))
    .join("\r\n");
  const content = new TextEncoder().encode(`\uFEFF${body}\r\n`);
  const isXlsx = implementation.name === "XlsxExport";
  const file = {
    id: newId(),
    runId: started.id,
    name: isXlsx ? "export.xlsx" : "export.csv",
    type: isXlsx
      ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
      : "text/csv; charset=utf-8",
    content,
  };
  database.runFiles.push(file);
  const done = {
    ...started,
    ending: { state: "Done" as const, finishedAt: mockNow(), doneCount: count },
  };
  database.runs[database.runs.indexOf(started)] = done;
  // The backend answers the run as started and a job finishes it; the mock's is done by the next read.
  return { value: publicRunOf(started, mockNow()) };
}

function exportValue(field: string, record: Record<string, unknown>): string {
  const document = record.document as Record<string, unknown> | undefined;
  const iterations = record.iterations as Array<Record<string, unknown>> | undefined;
  const iteration = iterations?.at(-1);
  if (field === "document.title" || field === "document.catalogId")
    return String(document?.[field.slice(9)] ?? "");
  if (field === "document.unit")
    return String((document?.unit as { value?: unknown } | null)?.value ?? "");
  if (field === "document.barcode") {
    const unit = document?.unit as { type?: string; value?: string } | null;
    if (unit?.type === "barcode") return unit.value ?? "";
    const record = knownCatalogRecords().find(
      (candidate) => candidate.catalogId === document?.catalogId,
    );
    const candidates = Object.entries(record?.barcodes ?? {})
      .filter(([, mappedUnit]) => mappedUnit === unit?.value)
      .map(([barcode]) => barcode);
    return new Set(candidates).size === 1 ? (candidates[0] ?? "") : "";
  }
  if (field === "iteration.shelfMark") return String(document?.shelfMark ?? "");
  if (field === "iteration.category") return String(iteration?.categoryId ?? "");
  if (field === "iteration.priority") return String(iteration?.priority ?? "");
  if (field === "iteration.project") return String(iteration?.projectId ?? "");
  if (field === "iteration.status") return String(iteration?.progress ?? "");
  if (field === "iteration.pages") return String(propertyOf(iteration, "page_count") ?? "");
  if (field === "request.number")
    return String(
      (record.requests as Array<Record<string, unknown>> | undefined)?.[0]?.number ?? "",
    );
  if (field === "request.askerCount")
    return String((record.requests as unknown[] | undefined)?.length ?? "");
  if (field === "list.number") {
    const listId = iteration?.listId;
    return String(database.lists.find((list) => list.id === listId)?.number ?? "");
  }
  if (field.startsWith("property.")) return String(propertyOf(document, field.slice(9)) ?? "");
  return "";
}

function propertyOf(owner: Record<string, unknown> | undefined, key: string): unknown {
  const properties = owner?.properties;
  if (!Array.isArray(properties)) return null;
  const property = properties.find((value) => value.key === key) as
    | { values?: unknown[] }
    | undefined;
  return property?.values?.at(-1) ?? null;
}

export function fileOf(session: Session, runId: string, fileId: string): MockRunFile | null {
  const run = database.runs.find((row) => row.id === runId);
  if (
    run === undefined ||
    (run.startedBy !== session.user.id &&
      !session.grants.some((grant) => grant.permission === "task.read"))
  )
    return null;
  return database.runFiles.find((file) => file.runId === runId && file.id === fileId) ?? null;
}

// The page the export was started from, as other manual runs name theirs.
function startedFrom(source: ExportRequest["source"]) {
  switch (source.kind) {
    case "requests":
      return { label: "Requests", path: "/requests" };
    case "validations":
      return { label: "Validations", path: "/review/documents" };
    case "tasks":
      return { label: "Tasks", path: "/tasks" };
    case "list":
      return {
        label: "Digitization Lists",
        path: `/lists/${"listId" in source ? source.listId : ""}`,
      };
    default:
      return { label: "Documents", path: "/documents" };
  }
}
