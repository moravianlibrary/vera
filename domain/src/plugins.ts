// Plugins ([PLG-model]): a kind is the job, an implementation the code that does it, with
// what it declares, and an instance a configured copy that runs. Other records name an instance by
// its summary; Plugins reads the whole of each. What a new version declares beside the one an
// instance runs is worked out here, for the upload and for moving an instance ([PLG-upgrade]).

import { z } from "zod";
import type { LanguageText } from "./language-text";
import { languageTextSchema } from "./language-text";

export type { StoredPluginImplementation, StoredPluginInstance } from "./plugin-store";

// PLG-kinds: in the order a document meets them, which Plugins lists them in.
export const pluginKinds = [
  "Identity",
  "Input",
  "Identifier",
  "Harvester",
  "CatalogAdapter",
  "PropertySource",
  "Registry",
  "Validation",
  "Restriction",
  "Custody",
  "Classifier",
  "ListGenerator",
  "Link",
  "PublicationDetector",
  "Message",
  "DeliveryChannel",
  "ExportProfile",
] as const;
export const pluginKindSchema = z.enum(pluginKinds);
export type PluginKind = z.infer<typeof pluginKindSchema>;

// PLG-api-capabilities: the optional operation names each kind may declare.
export const optionalOperationsByKind = {
  Identity: [],
  Input: ["readBarcode", "readPhoto", "entry"],
  Identifier: [],
  Harvester: [],
  CatalogAdapter: ["readLink", "search", "changes", "sync", "reparse"],
  PropertySource: [],
  Registry: [],
  Validation: ["prepare"],
  Restriction: [],
  Custody: [],
  Classifier: [],
  ListGenerator: [],
  Link: [],
  PublicationDetector: [],
  Message: [],
  DeliveryChannel: [],
  ExportProfile: [],
} as const satisfies Record<PluginKind, readonly string[]>;

export function operationsMatchKind(kind: PluginKind, operations: readonly string[]): boolean {
  const allowed = optionalOperationsByKind[kind];
  return operations.every((operation) => (allowed as readonly string[]).includes(operation));
}

// An instance as other records name it: what a run, a schedule or a filter points at.
// The records an export profile takes (EXPORT-records).
export const exportRecordSchema = z.enum([
  "documents",
  "requests",
  "validations",
  "tasks",
  "listMembers",
]);
export type ExportRecord = z.infer<typeof exportRecordSchema>;

export const pluginInstanceSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  names: z.object({ cs: z.string().optional(), en: z.string().optional() }),
  // The implementation it runs: "AlephOaiCatalogAdapter".
  plugin: z.string(),
  kind: pluginKindSchema,
  isEnabled: z.boolean(),
  exportRecords: z.array(exportRecordSchema).optional(),
});
export type PluginInstance = z.infer<typeof pluginInstanceSchema>;

// [PLG-triggers].
export const pluginTriggers = [
  "OnProposal",
  "OnIngest",
  "OnRecordChange",
  "OnSchedule",
  "OnDemand",
  "OnLogin",
  "OnEvent",
] as const;
export const pluginTriggerSchema = z.enum(pluginTriggers);
export type PluginTrigger = z.infer<typeof pluginTriggerSchema>;

export const generatorClasses = ["RuleBased", "AiBased"] as const;
export const generatorClassSchema = z.enum(generatorClasses);
export type GeneratorClass = z.infer<typeof generatorClassSchema>;

// A delivery channel provides one interface ([PLG-delivery-hooks]); an input one way into Propose.
export const channelInterfaces = ["Email", "Chat", "Webhook", "File"] as const;
// An identity is a button that redirects, or VERA's own form ([ACCESS-login-page]).
export const loginEntries = ["Redirect", "Form"] as const;
// What a harvester's agent proposes into: review, or already approved ([ACCESS-user-kinds]).
export const entryPoints = ["proposals", "additions"] as const;
export type EntryPoint = (typeof entryPoints)[number];

// What an implementation declares, each a closed list it keeps stable ([PLG-declares]).
// Its property tiers, which registry states count as a copy and its agent are only the defaults
// of each instance's policy (PLG-upgrade).
export const declarationsSchema = z.object({
  takesFiles: z.boolean().optional(),
  exportRecords: z.array(exportRecordSchema).optional(),
  // PLG-api-capabilities: optional operations are visible before plugin code loads.
  operations: z
    .array(
      z.enum([
        "readBarcode",
        "readPhoto",
        "entry",
        "readLink",
        "search",
        "changes",
        "sync",
        "reparse",
        "prepare",
      ]),
    )
    .optional(),
  properties: z.array(z.object({ key: z.string(), tier: z.number().int() })),
  identifierTypes: z.array(z.string()),
  // A raw state with no state is Unmapped, shown verbatim.
  rawStates: z.array(
    z.object({ raw: z.string(), state: z.string().nullable(), isExistingCopy: z.boolean() }),
  ),
  // What each rule checks, and the properties it reads: entering one by hand runs the checks
  // again (DOC-property-hand).
  rules: z.array(
    z.object({
      code: z.string(),
      label: languageTextSchema,
      reads: z.array(z.string()).optional(),
    }),
  ),
  agent: z.object({ name: z.string(), entryPoint: z.enum(entryPoints) }).nullable(),
  generatorClass: generatorClassSchema.nullable(),
  channelInterface: z.enum(channelInterfaces).nullable(),
  // PLG-declares: how a Delivery channel reaches a person, by the account's email or by a handle
  // read from an identity claim; absent or null, it reaches no person (WATCH-delivery).
  personReach: z
    .discriminatedUnion("by", [
      z.object({ by: z.literal("email") }),
      z.object({ by: z.literal("claim"), claim: z.string().min(1) }),
    ])
    .nullable()
    .optional(),
  loginEntry: z.enum(loginEntries).nullable(),
});
export type Declarations = z.infer<typeof declarationsSchema>;

// What each instance sets for itself, from its version's declarations (PLG-upgrade): the tier of
// each property it supplies, the registry states that count as an existing copy
// (REG-copy-not-gate), and a harvester's agent. `manual` alone is tier 100.
export const maxPluginTier = 99;
export const instancePolicySchema = z.object({
  tiers: z.array(z.object({ key: z.string(), tier: z.number().int().min(0).max(maxPluginTier) })),
  copyStates: z.array(z.string()),
  agent: z
    .object({ name: z.string().trim().min(1, "Name its agent"), entryPoint: z.enum(entryPoints) })
    .nullable(),
});
export type InstancePolicy = z.infer<typeof instancePolicySchema>;

export function defaultPolicyOf(declares: Declarations): InstancePolicy {
  return {
    tiers: declares.properties.map(({ key, tier }) => ({ key, tier })),
    copyStates: declares.rawStates.filter((state) => state.isExistingCopy).map(({ raw }) => raw),
    agent: declares.agent === null ? null : { ...declares.agent },
  };
}

// The policy carried to another version: what both declare keeps the instance's choice, what is
// new takes the new version's default, and what it retired goes.
export function policyForVersion(policy: InstancePolicy, declares: Declarations): InstancePolicy {
  const defaults = defaultPolicyOf(declares);
  const declaredRaw = new Set(declares.rawStates.map(({ raw }) => raw));
  const previousRaw = new Set(policy.copyStates);
  return {
    tiers: defaults.tiers.map(
      (entry) => policy.tiers.find((chosen) => chosen.key === entry.key) ?? entry,
    ),
    copyStates: [
      ...policy.copyStates.filter((raw) => declaredRaw.has(raw)),
      ...defaults.copyStates.filter((raw) => !previousRaw.has(raw)),
    ],
    agent: declares.agent === null ? null : (policy.agent ?? defaults.agent),
  };
}

// Why the policy does not fit what the version declares; null when it does.
export function policyMismatchOf(policy: InstancePolicy, declares: Declarations): string | null {
  const declaredKeys = declares.properties.map(({ key }) => key).toSorted();
  const keys = policy.tiers.map(({ key }) => key).toSorted();
  if (declaredKeys.join("\n") !== keys.join("\n")) {
    return "Give a tier to each property it supplies, and only those";
  }

  const declaredRaw = new Set(declares.rawStates.map(({ raw }) => raw));
  if (policy.copyStates.some((raw) => !declaredRaw.has(raw))) {
    return "Only a state the registry reports can count as a copy";
  }

  if ((declares.agent === null) !== (policy.agent === null)) {
    return declares.agent === null ? "It proposes nothing, so it has no agent" : "Name its agent";
  }

  return null;
}

// One field of an instance's configuration ([PLG-secrets]): a secret is stored apart and never
// sent back.
const configColumnSchema = z.object({
  key: z.string(),
  label: languageTextSchema,
  type: z.enum(["text", "number", "boolean", "reference", "exportField"]),
  suggest: z.enum(["documentType"]).optional(),
  reference: z
    .object({
      kind: z.enum(["category", "pluginInstance", "custody", "role", "exportField"]),
      pluginKind: z.string().optional(),
    })
    .optional(),
});

export const configFieldSchema = z.object({
  key: z.string(),
  label: languageTextSchema,
  help: languageTextSchema,
  type: z.enum(["text", "number", "boolean", "reference", "table", "choice", "jq"]).optional(),
  options: z.array(z.object({ value: z.string(), label: languageTextSchema })).optional(),
  input: z.string().optional(),
  reference: z
    .object({
      kind: z.enum(["category", "pluginInstance", "custody", "role", "exportField"]),
      pluginKind: z.string().optional(),
    })
    .optional(),
  columns: z.array(configColumnSchema).optional(),
  isSecret: z.boolean(),
  isRequired: z.boolean(),
});
export type ConfigField = z.infer<typeof configFieldSchema>;

// ---------------------------------------------------------------- versions

// "2.4.1" against "2.10.0", by number.
export function compareVersions(first: string, second: string): number {
  const partsOf = (version: string) => version.split(".").map((part) => Number.parseInt(part, 10));
  const [firstParts, secondParts] = [partsOf(first), partsOf(second)];
  for (let index = 0; index < Math.max(firstParts.length, secondParts.length); index += 1) {
    const difference = (firstParts[index] ?? 0) - (secondParts[index] ?? 0);
    if (difference !== 0) {
      return difference;
    }
  }

  return 0;
}

// VERA runs an implementation built against the same major contract version ([PLG-contract]).
export const runningContractVersion = "1.0";

export function isRunnableContract(contractVersion: string): boolean {
  const [major, minor] = contractVersion.split(".").map((part) => Number.parseInt(part, 10));
  const [runningMajor, runningMinor] = runningContractVersion
    .split(".")
    .map((part) => Number.parseInt(part, 10));
  return major === runningMajor && minor <= runningMinor;
}

export const declaredNameKinds = ["rule", "property", "rawState", "identifierType"] as const;
export type DeclaredNameKind = (typeof declaredNameKinds)[number];

export interface DeclaredName {
  readonly kind: DeclaredNameKind;
  readonly name: string;
  // A rule's label; none for the rest.
  readonly label: LanguageText | null;
}

export function declaredNamesOf(declarations: Declarations): DeclaredName[] {
  return [
    ...declarations.rules.map((rule) => ({
      kind: "rule" as const,
      name: rule.code,
      label: rule.label,
    })),
    ...declarations.properties.map((property) => ({
      kind: "property" as const,
      name: property.key,
      label: null,
    })),
    ...declarations.rawStates.map((state) => ({
      kind: "rawState" as const,
      name: state.raw,
      label: null,
    })),
    ...declarations.identifierTypes.map((type) => ({
      kind: "identifierType" as const,
      name: type,
      label: null,
    })),
  ];
}

export interface DeclarationDifference {
  readonly added: DeclaredName[];
  // A retired rule code stops being reported, so approvals made against it cover nothing.
  readonly retired: DeclaredName[];
  readonly configAdded: string[];
  readonly configDropped: string[];
}

interface Declared {
  readonly declares: Declarations;
  readonly configFields: readonly ConfigField[];
}

export function declarationDifferenceOf(from: Declared, to: Declared): DeclarationDifference {
  const keyOf = (name: DeclaredName) => `${name.kind}:${name.name}`;
  const [fromNames, toNames] = [declaredNamesOf(from.declares), declaredNamesOf(to.declares)];
  const fromKeys = new Set(fromNames.map(keyOf));
  const toKeys = new Set(toNames.map(keyOf));
  const fromFields = new Set(from.configFields.map((field) => field.key));
  const toFields = new Set(to.configFields.map((field) => field.key));
  return {
    added: toNames.filter((name) => !fromKeys.has(keyOf(name))),
    retired: fromNames.filter((name) => !toKeys.has(keyOf(name))),
    configAdded: [...toFields].filter((key) => !fromFields.has(key)),
    configDropped: [...fromFields].filter((key) => !toFields.has(key)),
  };
}

export function isUnchanged(difference: DeclarationDifference): boolean {
  return (
    difference.added.length +
      difference.retired.length +
      difference.configAdded.length +
      difference.configDropped.length ===
    0
  );
}
