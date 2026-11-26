// DEC-0024: turns the old text ids of seeds, fixtures, tests and recordings into the uuids that
// replace them, the same way in every file, so a converted seed and a converted test still agree.
//
// A legacy id becomes KKKKKKKK-0000-7000-8000-NNNNNNNNNNNN: K is the kind's code, N the old
// number, so `c22` reads 00000005-0000-7000-8000-000000000022. A number written with a leading
// zero (`E01`) is padded with `a`, so it never meets `E1`. An id with no number (a watchlist, a
// publication link, a shipped instance's name) takes the kind's code with `ff` in front and the
// first twelve hex digits of its SHA-1. `pt<n>` becomes its implementation's descriptor id.
//
//   bun seeds/tools/legacy-ids.ts map <id>...         prints each id's uuid, and its number
//   bun seeds/tools/legacy-ids.ts convert <file>...   rewrites the files in place
//
// convert rewrites a JSON file's string values and object keys that are whole legacy ids, and in
// any other file the quoted string literals ("c22", 'c22') and bare object keys (`c22:`) that are.

import { createHash } from "node:crypto";
import { readFileSync, writeFileSync } from "node:fs";


type Kind = { code: string; pattern: RegExp; number?: (match: RegExpMatchArray) => string };

// Order matters: longer prefixes first.
const kinds: Kind[] = [
  { code: "00000025", pattern: /^IT(\d+)-L(\d+)$/ }, // publication links: hashed below
  { code: "00000018", pattern: /^IT(\d+)$/ }, // iterations
  { code: "00000021", pattern: /^HD-(\d+)$/ }, // hook deliveries
  { code: "00000023", pattern: /^DL-(\d+)$/ }, // hook deliveries, older form
  { code: "00000022", pattern: /^X-(\d+)$/ }, // hook attempts
  { code: "00000020", pattern: /^H-(\d+)$/ }, // hooks
  { code: "00000013", pattern: /^T-(\d+)$/, number: (m) => `T-${Number(m[1])}` }, // runs
  { code: "00000014", pattern: /^B-(\d+)$/, number: (m) => `B-${m[1]}` }, // batches
  { code: "00000015", pattern: /^L-(\d{4})-(\d{3})$/, number: (m) => `L-${m[1]}-${m[2]}` }, // lists
  { code: "00000004", pattern: /^pc(\d+)$/ }, // request custodies
  { code: "00000010", pattern: /^pi(\d+)$/ }, // plugin instances
  { code: "00000011", pattern: /^up(\d+)$/ }, // plugin uploads
  { code: "00000001", pattern: /^u(\d+)$/ }, // users
  { code: "00000002", pattern: /^a(\d+)$/ }, // agents (users)
  { code: "00000003", pattern: /^g(\d+)$/ }, // groups
  { code: "00000005", pattern: /^c(\d+)$/ }, // categories
  { code: "00000006", pattern: /^p(\d+)$/ }, // projects
  { code: "00000007", pattern: /^i(\d+)$/ }, // intentions
  { code: "00000008", pattern: /^t(\d+)$/ }, // intention templates
  { code: "00000009", pattern: /^d(\d+)$/ }, // mixes
  { code: "00000012", pattern: /^s(\d+)$/ }, // schedules
  { code: "00000016", pattern: /^D(\d+)$/ }, // documents
  { code: "00000017", pattern: /^R(\d+)$/, number: (m) => String(Number(m[1])) }, // requests
  { code: "00000019", pattern: /^E(\d+)$/ }, // events
  { code: "00000024", pattern: /^k(\d+)$/ }, // correlations
];
const hashedKinds: Kind[] = [
  { code: "00000026", pattern: /^W-[\w-]+$/ }, // watchlists
];
const instanceCode = "00000010";

// The shipped instances are named, not numbered: the names the installation seeds had (f8ca9651).
const namedInstances = new Set<string>(["local-accounts-installation", "mailto-message-installation", "smtp-mailer-installation", "aleph-mzk01", "aleph-mzk03"]);
// pt<n> becomes the descriptor id the base seed gave it before its conversion (f8ca9651).
const descriptors = new Map<string, string>([
  ["pt1", "cz.mzk.vera.aleph-catalog-adapter"],
  ["pt2", "cz.mzk.vera.kramerius-registry"],
  ["pt3", "cz.mzk.vera.rdczregistry"],
  ["pt4", "cz.mzk.vera.page-count-predictor"],
  ["pt5", "cz.mzk.vera.issnharvester"],
  ["pt26", "cz.mzk.vera.kramerius-harvester"],
  ["pt6", "cz.mzk.vera.catalog-validity"],
  ["pt7", "cz.mzk.vera.language-check"],
  ["pt25", "cz.mzk.vera.copyright-rule"],
  ["pt19", "cz.mzk.vera.jq-custody"],
  ["pt9", "cz.mzk.vera.barcode-reader"],
  ["pt10", "cz.mzk.vera.cover-recognition"],
  ["pt11", "cz.mzk.vera.priority-then-mix"],
  ["pt12", "cz.mzk.vera.shelf-advisor"],
  ["pt20", "cz.mzk.vera.oidc-identity"],
  ["pt22", "cz.mzk.vera.local-accounts"],
  ["pt29", "cz.mzk.vera.kramerius-link"],
  ["pt30", "cz.mzk.vera.kramerius-publication-detector"],
  ["pt31", "cz.mzk.vera.pattern"],
  ["pt23", "cz.mzk.vera.mailto-message"],
  ["pt24", "cz.mzk.vera.slack-message"],
  ["pt13", "cz.mzk.vera.smtp-mailer"],
  ["pt14", "cz.mzk.vera.mailgun-mailer"],
  ["pt15", "cz.mzk.vera.slack-notifier"],
  ["pt17", "cz.mzk.vera.http-webhook"],
  ["pt18", "cz.mzk.vera.sftp-drop"],
  ["pt27", "cz.mzk.vera.place-of-publication"],
  ["pt28", "cz.mzk.vera.material-type"],
  ["pt32", "cz.mzk.vera.entry-link"],
  ["pt39", "cz.mzk.vera.slack-bot-message"],
  ["pt40", "cz.mzk.vera.shelf-mark-recognition"],
  ["pt41", "cz.mzk.vera.catalog-card-recognition"],
  ["pt42", "cz.mzk.vera.dnnto-from-catalog"],
  ["pt43", "cz.mzk.vera.sftp-file"],
  ["pt44", "cz.mzk.vera.google-sheet"],
  ["pt45", "cz.mzk.vera.xml-dump-catalog-adapter"],
  ["pt46", "cz.mzk.vera.marc-extent-page-count"],
  ["pt47", "cz.mzk.vera.sibling-volume-page-count"],
  ["pt48", "cz.mzk.vera.shelf-mark-to-size"],
  ["pt49", "cz.mzk.vera.jq-property"],
]);

const shape = (code: string, tail: string) => `${code}-0000-7000-8000-${tail}`;
const hashed = (code: string, id: string) =>
  shape(`ff${code.slice(2)}`, createHash("sha1").update(id).digest("hex").slice(0, 12));

export function legacyId(id: string): { uuid: string; number?: string } | undefined {
  if (/^pt\d+$/.test(id)) {
    const descriptor = descriptors.get(id);
    // An implementation the base seed does not know (one a test makes up) is left for a person.
    if (descriptor === undefined) {
      console.error(`legacy-ids: ${id} has no descriptor id in seeds/base.json; left as it is`);
      return undefined;
    }
    return { uuid: descriptor };
  }
  if (namedInstances.has(id)) return { uuid: hashed(instanceCode, id) };
  for (const kind of hashedKinds) if (kind.pattern.test(id)) return { uuid: hashed(kind.code, id) };
  for (const kind of kinds) {
    const match = id.match(kind.pattern);
    if (match === null) continue;
    if (kind.code === "00000025") return { uuid: hashed(kind.code, id) };
    const digits = match.slice(1).join("");
    if (digits.length > 12) throw new Error(`${id} has more than twelve digits`);
    const fixedWidth = kind.code === "00000014" || kind.code === "00000015";
    const pad = digits.startsWith("0") && digits.length > 1 && !fixedWidth ? "a" : "0";
    return { uuid: shape(kind.code, digits.padStart(12, pad)), number: kind.number?.(match) };
  }
  return undefined;
}

// A validation rule's code (`R07`, `R11`) looks like a request id; under these keys it is a code.
const codeKeys = new Set(["ruleCode", "rule", "code"]);

function convertJson(value: unknown, count: { n: number }): unknown {
  if (Array.isArray(value)) return value.map((item) => convertJson(item, count));
  if (value !== null && typeof value === "object")
    return Object.fromEntries(
      Object.entries(value).map(([key, item]) => {
        const mapped = legacyId(key);
        if (mapped !== undefined) count.n++;
        const kept = codeKeys.has(key) && typeof item === "string";
        return [mapped?.uuid ?? key, kept ? item : convertJson(item, count)];
      }),
    );
  if (typeof value !== "string") return value;
  const mapped = legacyId(value);
  if (mapped === undefined) return value;
  count.n++;
  return mapped.uuid;
}

function convertSource(text: string, count: { n: number }): string {
  const quoted = text.replace(/(["'])([A-Za-z][\w-]*)\1/g, (literal, quote: string, id: string, at: number) => {
    if (/\b(ruleCode|rule|code)["']?\s*:\s*$/.test(text.slice(Math.max(0, at - 30), at))) return literal;
    const mapped = legacyId(id);
    if (mapped === undefined) return literal;
    count.n++;
    return `${quote}${mapped.uuid}${quote}`;
  });
  // An id written as a bare object key (`u1: …`, `{ R16: [...] }`) becomes a quoted one.
  return quoted.replace(
    /(^[ \t]*|[{,][ \t]*)([A-Za-z]\w*)([ \t]*:)(?!:)/gm,
    (literal, before: string, id: string, colon: string) => {
      const mapped = legacyId(id);
      if (mapped === undefined) return literal;
      count.n++;
      return `${before}"${mapped.uuid}"${colon}`;
    },
  );
}

if (import.meta.main) {
  const [command, ...args] = Bun.argv.slice(2);
  if (command === "map") {
    for (const id of args) {
      const mapped = legacyId(id);
      console.log(id, mapped === undefined ? "(not a legacy id)" : mapped.uuid, mapped?.number ?? "");
    }
  } else if (command === "convert") {
    for (const file of args) {
      const text = readFileSync(file, "utf8");
      const count = { n: 0 };
      const out = file.endsWith(".json")
        ? `${JSON.stringify(convertJson(JSON.parse(text), count), null, 2)}\n`
        : convertSource(text, count);
      if (count.n > 0) writeFileSync(file, out);
      console.log(`${file}: ${count.n}`);
    }
  } else {
    console.error("usage: legacy-ids.ts map <id>... | convert <file>...");
    process.exit(2);
  }
}
