// Starts the requested fault experiment and records observations without changing VERA.
import { report, writeResults } from "./results";
import { runScenario } from "./scenarios/index";

const all = [
  "db-down",
  "db-slow",
  "catalog-down-sync",
  "catalog-down-propose",
  "catalog-flaky",
  "worker-kill",
  "api-restart",
  "collector-down",
  "mail-down",
  "login-provider-down",
  "kramerius-down",
  "kramerius-slow",
  "two-workers",
  "worker-away",
  "plugin-hangs",
  "db-connections",
  "table-lock",
  "two-apis-start",
  "disk-full",
];
const selected = Bun.argv.slice(2);
const scenarios = selected.length ? selected : all;
let failed = false;
const observations = [];
for (const scenario of scenarios) {
  // A scenario that throws is a finding too; the rest still run.
  const checks = await runScenario(scenario).catch((error: unknown) => [
    report(`${scenario} ran to the end`, "no error", String(error), false),
  ]);
  failed ||= checks.some((item) => !item.pass);
  console.log(`Recorded ${checks.length} checks for ${scenario}`);
  observations.push(...checks);
}
await writeResults(observations);
process.exitCode = failed ? 1 : 0;
