const [scenario, countText, roleId, outputPath] = process.argv.slice(2);
if (!scenario || !countText || !roleId || !outputPath) {
  throw new Error("Usage: bun tools/load/accounts.ts <scenario> <count> <role> <output.json>");
}

const api = (process.env.API_URL || "http://127.0.0.1:8500/api").replace(/\/$/, "");
const authApi = (process.env.AUTH_URL || "http://127.0.0.1:8082/api").replace(/\/$/, "");
const admin = process.env.LOAD_USERNAME;
const adminPassword = process.env.LOAD_PASSWORD;
const virtualPassword = process.env.LOAD_VU_PASSWORD || "performance-load-user-password";
if (!admin || !adminPassword)
  throw new Error("Set LOAD_USERNAME and LOAD_PASSWORD for the first administrator.");

type Category = { id: string; parentId: string | null };
type PendingRow = {
  decision: string;
  record: {
    document: { id: string };
    requests: { existingCopies: unknown[]; checkedAt: string | null }[];
    iterations: { categoryId: string }[];
  };
  suggestion: { categoryId: string } | null;
};
type RequestPage = { items: PendingRow[] };

async function request(base: string, path: string, body?: unknown, cookie?: string) {
  const response = await fetch(`${base}${path}`, {
    method: body === undefined ? "GET" : "POST",
    headers: {
      ...(body === undefined ? {} : { "Content-Type": "application/json" }),
      ...(cookie ? { Cookie: cookie } : {}),
    },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  return response;
}

async function login(base: string, username: string, password: string) {
  const entriesResponse = await request(base, "/login");
  if (!entriesResponse.ok)
    throw new Error(`Could not read local login entries (${entriesResponse.status}).`);
  const entries = (await entriesResponse.json()) as { instanceId: string; entry: string }[];
  const entry = entries.find((candidate) => candidate.entry === "form");
  if (!entry) throw new Error("No local account login entry is enabled.");
  const response = await request(base, `/login/${entry.instanceId}`, { username, password });
  if (response.status !== 204)
    throw new Error(`Local login for ${username} failed (${response.status}).`);
  const cookie = response.headers.getSetCookie().find((value) => value.startsWith("vera_session="));
  if (!cookie) throw new Error(`Local login for ${username} did not return a session cookie.`);
  const value = cookie.split(";", 1)[0];
  if (!value) throw new Error(`Local login for ${username} returned an empty session cookie.`);
  return value;
}

// The generated seed replaces the installation's administrator; the seed loader (the testing
// backend on the same database) opens a session for the seed's own administrator.
async function seededAdminSession() {
  const control = `${authApi.replace(/\/api$/, "")}/_engine`;
  // The loader keeps the seed's clock; a session it opens then would already be expired for the API.
  const clock = await fetch(`${control}/clock`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ at: new Date().toISOString() }),
  });
  // 409: the clock is already past now (a session opened earlier moved it), which is as good.
  if (!clock.ok && clock.status !== 409)
    throw new Error(`Could not set the seed loader's clock (${clock.status}).`);
  const response = await fetch(`${control}/sessions`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ userId: seededAdminId }),
  });
  if (!response.ok)
    throw new Error(`Could not open the seeded administrator's session (${response.status}).`);
  const cookie = response.headers.getSetCookie().find((value) => value.startsWith("vera_session="));
  if (!cookie) throw new Error("The seeded administrator's session set no cookie.");
  return cookie.split(";", 1)[0] as string;
}

const seededAdminId = process.env.LOAD_ADMIN_ID || "00000001-0000-7000-8000-000000000003";
const adminCookie = await login(api, admin, adminPassword).catch(seededAdminSession);
const runKey = `${Date.now()}-${crypto.randomUUID().slice(0, 8)}`;
const accounts: { username: string; password: string }[] = [];
for (let index = 1; index <= Number(countText); index++) {
  const username = `load-${scenario}-${runKey}-${index}`;
  const response = await request(
    api,
    "/access/users",
    {
      name: `Load ${scenario} ${index}`,
      username,
      email: `${username}@example.org`,
      roleIds: [roleId],
    },
    adminCookie,
  );
  if (!response.ok)
    throw new Error(
      `Could not create ${roleId} account ${username} (${response.status}): ${await response.text()}`,
    );
  accounts.push({ username, password: virtualPassword });
}

const result: { accounts: typeof accounts; targets?: unknown[]; curatorsPerProposal?: number } = {
  accounts,
};
if (scenario === "propose-burst") {
  // Real catalog records, those the seed has not asked for first: new documents, then joins.
  const seed = JSON.parse(await Bun.file("seeds/volume.json").text()) as {
    collections: { documents: { catalogId: string }[] };
    fakes: { catalogRecords: { catalogId: string }[] };
  };
  const asked = new Set(seed.collections.documents.map((document) => document.catalogId));
  const catalogIds = [...new Set(seed.fakes.catalogRecords.map((record) => record.catalogId))];
  result.targets = [
    ...catalogIds.filter((catalogId) => !asked.has(catalogId)),
    ...catalogIds.filter((catalogId) => asked.has(catalogId)),
  ];
}
if (scenario === "decide-race") {
  const firstCurator = accounts[0];
  if (!firstCurator) throw new Error("Race setup needs at least one curator account.");
  const curatorCookie = await login(authApi, firstCurator.username, firstCurator.password);
  const raceApi = async (path: string) => {
    const response = await request(authApi, path, undefined, curatorCookie);
    if (!response.ok) throw new Error(`Race setup could not read ${path} (${response.status}).`);
    return response.json() as Promise<unknown>;
  };
  const proposals = (await raceApi("/requests?limit=100&decision=Pending")) as RequestPage;
  const categoryData = await raceApi("/categories");
  const categories = Array.isArray(categoryData) ? (categoryData as Category[]) : [];
  const children = new Set(categories.map((category) => category.parentId).filter(Boolean));
  const leafCategory = categories.find((category) => !children.has(category.id))?.id;
  const pending = proposals.items
    .filter((row) => row.decision === "Pending")
    .filter((row) => !row.record.requests.some((item) => item.existingCopies?.length))
    // A proposal whose checks have not answered is refused (proposal.checks_pending), not raced.
    .filter((row) => row.record.requests.every((item) => item.checkedAt != null))
    .map((row) => ({
      documentId: row.record.document.id,
      categoryId:
        row.suggestion?.categoryId || row.record.iterations.at(-1)?.categoryId || leafCategory,
      iterationCountBefore: row.record.iterations.length,
    }))
    .filter((target) => target.documentId && target.categoryId);
  const proposalsPerRace = Number(process.env.RACE_PROPOSALS || 4);
  const curatorsPerProposal = Number(process.env.RACE_CURATORS_PER_PROPOSAL || 3);
  if (pending.length < proposalsPerRace) {
    throw new Error(
      `Need ${proposalsPerRace} pending proposals without existing copies; found ${pending.length}.`,
    );
  }
  if (accounts.length < proposalsPerRace * curatorsPerProposal) {
    throw new Error("Not enough curator accounts for the configured simultaneous approval races.");
  }
  result.targets = pending.slice(0, proposalsPerRace);
  result.curatorsPerProposal = curatorsPerProposal;
}

await Bun.write(outputPath, `${JSON.stringify(result)}\n`);
