import { access, mkdir, readFile, writeFile } from "node:fs/promises";
import { join, relative } from "node:path";

type Mutant = { file: string; line: number; mutator: string; status: string };
type Score = { module: string; score: string; survivors: Mutant[] };

const root = new URL("../../", import.meta.url).pathname;
const date = new Date().toISOString().slice(0, 10);
const outDir = join(root, "tools/mutation/out", date);
const scores: Score[] = [];

function xmlMutants(xml: string): Mutant[] {
  return [...xml.matchAll(/<mutation\b([^>]*)>([\s\S]*?)<\/mutation>/g)].map(([, attrs, body]) => {
    const value = (name: string) =>
      new RegExp(`<${name}>([^<]*)</${name}>`).exec(body)?.[1] ?? "unknown";
    const attr = (name: string) => new RegExp(`${name}=['"]([^'"]*)['"]`).exec(attrs)?.[1] ?? "";
    return {
      file: value("sourceFile"),
      line: Number(value("lineNumber")),
      mutator: value("mutator"),
      status: attr("status"),
    };
  });
}

// A module whose report is missing was not run; the summary says so instead of failing.
async function present(module: string, report: string) {
  const found = await access(report).then(
    () => true,
    () => false,
  );
  if (!found) scores.push({ module, score: "not run", survivors: [] });
  return found;
}

function percent(killed: number, counted: number) {
  return `${counted ? Math.round((killed * 10000) / counted) / 100 : 0}% (${killed}/${counted})`;
}

async function readPit(module: string) {
  const report = join(root, "backend", module, "build/reports/pitest/mutations.xml");
  if (!(await present(`PIT ${module}`, report))) return;
  const mutants = xmlMutants(await readFile(report, "utf8"));
  const killed = mutants.filter((mutant) => ["KILLED", "TIMED_OUT"].includes(mutant.status)).length;
  const counted =
    killed + mutants.filter((mutant) => ["SURVIVED", "NO_COVERAGE"].includes(mutant.status)).length;
  scores.push({
    module: `PIT ${module}`,
    score: percent(killed, counted),
    survivors: mutants.filter((mutant) => ["SURVIVED", "NO_COVERAGE"].includes(mutant.status)),
  });
}

async function readStryker(module: string) {
  const report = join(root, module, "reports/mutation/mutation.json");
  if (!(await present(`Stryker ${module}`, report))) return;
  const json = JSON.parse(await readFile(report, "utf8")) as {
    files?: Record<
      string,
      {
        mutants?: Array<{
          location?: { start?: { line?: number } };
          mutatorName?: string;
          status?: string;
        }>;
      }
    >;
    threshold?: { high?: number };
    schemaVersion?: string;
  };
  const mutants: Mutant[] = Object.entries(json.files ?? {}).flatMap(([file, entry]) =>
    (entry.mutants ?? []).map((mutant) => ({
      // Stryker names files relative to where it ran, the repository root.
      file: relative(root, join(root, file)),
      line: mutant.location?.start?.line ?? 0,
      mutator: mutant.mutatorName ?? "unknown",
      status: mutant.status ?? "unknown",
    })),
  );
  const killed = mutants.filter((mutant) => ["Killed", "Timeout"].includes(mutant.status)).length;
  const missed = mutants.filter((mutant) => ["Survived", "NoCoverage"].includes(mutant.status));
  scores.push({
    module: `Stryker ${module}`,
    score: percent(killed, killed + missed.length),
    survivors: missed,
  });
}

await Promise.all([
  readPit("domain"),
  readStryker("domain"),
  readStryker("contract"),
  ...[
    "plugins/aleph-oai-catalog-adapter",
    "plugins/kramerius-registry",
    "plugins/priority-then-mix",
    "plugins/jq-custody",
    "plugins/material-type",
    "plugins/shelf-mark-to-size",
    "plugins/smtp-mailer",
    "plugins/mailto-message",
  ].map(readPit),
]);

const lines = [
  "# Mutation testing summary",
  "",
  `Run date: ${date}`,
  "",
  "## Scores",
  "",
  "| Module | Score |",
  "|---|---:|",
  ...scores.map(({ module, score }) => `| ${module} | ${score} |`),
  "",
  "## Surviving mutants",
  "",
];
for (const { module, survivors } of scores) {
  lines.push(`### ${module}`, "");
  if (survivors.length === 0) lines.push("None.", "");
  else {
    const byFile = Map.groupBy(survivors, (mutant) => mutant.file);
    for (const [file, entries] of byFile) {
      lines.push(`- **${file}**`);
      for (const mutant of entries) lines.push(`  - line ${mutant.line}: ${mutant.mutator}`);
    }
    lines.push("");
  }
}
await mkdir(outDir, { recursive: true });
await writeFile(join(outDir, "summary.md"), `${lines.join("\n")}\n`);
console.log(join(outDir, "summary.md"));
