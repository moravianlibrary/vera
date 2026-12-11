// The complete on-disk seed format: the seed tools write it, and the backend loader reads it
// through its JSON Schema.

import { hookConditionsSchema, hookRetrySchema } from "@vera/contract/hooks";
import { intentionRowSchema } from "@vera/contract/intentions";
import { mixTreeSchema } from "@vera/contract/mixes";
import { requestLimitSchema, uploadReadingSchema } from "@vera/contract/plugins";
import { watchlistViewerSchema } from "@vera/contract/watchlists";
import {
  accessGroupSchema,
  identitySchema,
  mappedRoleSchema,
  roleSchema,
} from "@vera/domain/access";
import {
  batchSchema,
  categorySchema,
  digitizationListSchema,
  distributionSchema,
  documentSchema,
  intentionSchema,
  intentionTemplateSchema,
  iterationSchema,
  projectSchema,
  registryStateSchema,
  requestSchema,
  userSchema,
  watchlistSchema,
} from "@vera/domain/entities";
import { eventEntrySchema } from "@vera/domain/events";
import { languageTextSchema } from "@vera/domain/language-text";
import { namesSchema, textSchema } from "@vera/domain/names";
import { proposalItemSchema } from "@vera/domain/plugin-api/input";
import type { StoredPluginImplementation } from "@vera/domain/plugin-store";
import {
  configFieldSchema,
  declarationsSchema,
  exportRecordSchema,
  instancePolicySchema,
  pluginKindSchema,
  pluginTriggerSchema,
} from "@vera/domain/plugins";
import { propertyDefinitionSchema } from "@vera/domain/properties";
import type { StoredRequestCustody } from "@vera/domain/request-custody";
import { cadenceSchema, overlapSchema } from "@vera/domain/schedules";
import { z } from "zod";

const id = z.string().min(1);
const entityId = z.uuid();
const userAccess = z.strictObject({
  handRoleIds: z.array(id),
  mappedRoles: z.array(mappedRoleSchema),
  identities: z.array(identitySchema),
  entry: z.string().nullable(),
  suspendedAt: z.iso.datetime().nullable().optional(),
});
const objectMap = <T extends z.ZodType>(value: T) => z.record(id, value);
const project = projectSchema;
const seedWatchlist = watchlistSchema
  .extend({
    ownerId: id.optional(),
    filterVersion: z.number().optional(),
    copiedFrom: id.optional(),
  })
  .strict();
const storedPluginVersion = z.strictObject({
  version: z.string(),
  contractVersion: z.string(),
  maxInstances: z.number().int().positive().nullable().optional(),
  signer: z.string(),
  installedAt: z.string(),
  installedBy: id,
  triggers: z.array(pluginTriggerSchema),
  declares: declarationsSchema,
  configFields: z.array(configFieldSchema),
});
const storedPluginImplementation = z.strictObject({
  id,
  descriptorId: z.string(),
  name: z.string(),
  kind: pluginKindSchema,
  description: z.string(),
  versions: z.array(storedPluginVersion),
}) satisfies z.ZodType<StoredPluginImplementation>;
const settings = z.discriminatedUnion("kind", [
  z.strictObject({
    kind: z.literal("Identity"),
    labels: namesSchema,
    order: z.number(),
    userIdClaim: z.string(),
    defaultRoleId: id.nullable(),
    matchByEmail: z.boolean(),
    mappings: z.array(z.strictObject({ claim: z.string(), roleId: id })),
  }),
  z.strictObject({ kind: z.literal("Custody"), custodyId: id }),
  z.strictObject({ kind: z.literal("Restriction"), catalogBases: z.array(z.string()) }),
  z.strictObject({ kind: z.enum(["Message", "Classifier", "Identifier"]), order: z.number() }),
  z.strictObject({ kind: z.literal("ExportProfile"), records: z.array(exportRecordSchema).min(1) }),
]);
const storedPluginInstance = z.strictObject({
  id: entityId,
  name: z.string(),
  names: z.object({ cs: z.string().optional(), en: z.string().optional() }).optional(),
  implementationId: id,
  version: z.string().optional(),
  isEnabled: z.boolean(),
  configuration: z.record(z.string(), z.string()),
  // PLG-bases; absent for every base.
  catalogBases: z.array(z.string()).optional(),
  // PLG-api-session; absent for VERA's default.
  requestLimit: requestLimitSchema.nullable().optional(),
  triggers: z.array(pluginTriggerSchema),
  settings: settings.nullable().optional(),
  policy: instancePolicySchema.optional(),
  createdBy: id.optional(),
  createdAt: z.string(),
  lastRunAt: z.string().nullable().optional(),
  isDeleted: z.boolean().optional(),
  isPredefined: z.boolean().optional(),
});
const shippedPlugin = z.strictObject({
  package: z.string().min(1),
  instances: z.array(
    z.strictObject({
      id: entityId,
      names: namesSchema,
      configuration: z.record(z.string(), z.string()),
      settings: settings.nullable(),
      triggers: z.array(pluginTriggerSchema),
      isEnabled: z.boolean(),
      // Installed on the first administrator's behalf; a pause reason ships the schedule paused.
      schedules: z
        .array(
          z.strictObject({
            id: entityId,
            names: namesSchema,
            cadence: cadenceSchema,
            overlap: overlapSchema,
            pauseReason: z.string().min(1).nullable(),
          }),
        )
        .optional(),
    }),
  ),
});
const storedRequestCustody = z.strictObject({
  id: entityId,
  name: z.string(),
  names: namesSchema,
  descriptions: textSchema,
  isFallback: z.boolean(),
  memberIds: z.array(id),
  groupIds: z.array(id),
}) satisfies z.ZodType<StoredRequestCustody>;
const seedCollections = z.strictObject({
  users: z.array(userSchema.extend({ id: entityId })),
  roles: z.array(roleSchema),
  // How each person signs in and holds their roles, as the mock's fixtures keep it.
  userAccess: objectMap(userAccess),
  categories: z.array(categorySchema.extend({ id: entityId })),
  groups: z.array(accessGroupSchema.extend({ id: entityId })),
  categoryMembers: objectMap(z.array(id)),
  projects: z.array(project).optional(),
  intentions: z.array(intentionSchema).optional(),
  archivedIntentionRows: objectMap(intentionRowSchema).optional(),
  archivedIntentionMixes: objectMap(mixTreeSchema).optional(),
  archivedIntentionCategories: objectMap(z.array(categorySchema)).optional(),
  distributions: z.array(distributionSchema).optional(),
  intentionTemplates: z.array(intentionTemplateSchema).optional(),
  lists: z
    .array(
      z
        .object({
          id: entityId,
          number: z.string(),
          name: z.string(),
          startsOn: z.string(),
          endsOn: z.string(),
          targetPages: z.number().nullable(),
          generated: digitizationListSchema.shape.generated,
          createdBy: id,
          createdAt: z.iso.datetime(),
          done: digitizationListSchema.shape.done,
        })
        .strict(),
    )
    .optional(),
  batches: z
    .array(batchSchema.omit({ size: true }).extend({ id: entityId, number: z.string() }))
    .optional(),
  requestCustodies: z.array(storedRequestCustody).optional(),
  documents: z.array(documentSchema.extend({ id: entityId })).optional(),
  iterations: z.array(iterationSchema.extend({ id: entityId })).optional(),
  requests: z
    .array(
      requestSchema.and(
        z.strictObject({
          id: entityId,
          number: z.string(),
          // L113: a generated seed carries what its custody and classifier plugins would answer,
          // so loading it calls no plugin. Without them the loader asks the plugins.
          placements: z.array(entityId).optional(),
          suggestion: z
            .strictObject({
              categoryId: entityId,
              classifierId: entityId,
              reason: languageTextSchema,
            })
            .nullable()
            .optional(),
        }),
      ),
    )
    .optional(),
  statusLog: z.array(eventEntrySchema).optional(),
  watchlists: z.array(seedWatchlist).optional(),
  watchlistViewers: z
    .array(z.strictObject({ userId: id, watchlistId: id, ...watchlistViewerSchema.shape }))
    .optional(),
  watchlistEntries: z
    .array(
      z.strictObject({
        userId: id,
        watchlistId: id,
        recordId: id,
        enteredAt: z.string(),
        baseline: z.boolean(),
        filterVersion: z.number().int().positive().optional(),
        deliveredAt: z.record(z.string(), z.iso.datetime()).optional(),
        pushDeliveredAt: z.iso.datetime().nullable().optional(),
      }),
    )
    .optional(),
  watchlistBaselines: z.array(id).optional(),
  pluginImplementations: z.array(storedPluginImplementation).optional(),
  pluginInstances: z.array(storedPluginInstance).optional(),
  hooks: z
    .array(
      z.strictObject({
        id: entityId,
        name: z.string(),
        event: z.string(),
        conditions: hookConditionsSchema,
        channelId: id,
        recipient: z.string(),
        message: z.string(),
        batch: z
          .strictObject({
            waitMinutes: z.number(),
            maxMinutes: z.number(),
            by: z.enum(["recipient", "all"]),
          })
          .nullable(),
        retry: hookRetrySchema,
        state: z.enum(["active", "paused"]),
        createdBy: id,
        createdAt: z.string(),
        pause: z.object({ by: id, at: z.string(), reason: z.string() }).nullable(),
        recipientPreference: z
          .object({ label: z.string(), defaultEnabled: z.boolean() })
          .nullable()
          .optional(),
      }),
    )
    .optional(),
  hookDeliveries: z
    .array(
      z.strictObject({
        id: entityId,
        hookId: id,
        recipient: z.string(),
        subjects: z.array(id),
        event: z.string(),
        publicText: z.string(),
        state: z.enum(["waiting", "gave_up", "sent", "discarded", "suppressed"]),
        firstAt: z.string(),
        lastAt: z.string(),
        sendAt: z.string().nullable(),
        attempts: z.number().int(),
        lastError: z.string().nullable(),
      }),
    )
    .optional(),
  hookAttempts: z
    .array(
      z.strictObject({
        id: entityId,
        deliveryId: id,
        at: z.string(),
        result: z.enum(["sent", "failed"]),
        detail: z.string(),
        durationMs: z.number().int(),
      }),
    )
    .optional(),
  pluginUploads: z.array(uploadReadingSchema).optional(),
  runs: z
    .array(
      z.strictObject({
        ending: z
          .object({
            state: z.enum(["Done", "Failed", "Cancelled", "Skipped"]),
            finishedAt: z.string(),
            doneCount: z.number(),
          })
          .nullable(),
        failure: z.string().nullable(),
        note: z.string().nullable(),
        cancelledBy: id.nullable(),
        rerunOf: id.nullable(),
        id: entityId,
        number: z.string(),
        what: z.string(),
        instanceId: id.nullable(),
        coreName: z.string().nullable(),
        trigger: z.discriminatedUnion("kind", [
          z.strictObject({ kind: z.literal("schedule"), scheduleId: id, cadence: cadenceSchema }),
          z.strictObject({
            kind: z.literal("manual"),
            from: z.strictObject({ label: z.string(), path: z.string() }),
          }),
          z.strictObject({
            kind: z.literal("approval"),
            from: z.strictObject({ label: z.string(), path: z.string() }),
          }),
          z.strictObject({
            kind: z.literal("repeat"),
            templateId: id,
            name: z.string(),
            cadence: cadenceSchema,
          }),
        ]),
        startedBy: id.nullable(),
        startedAt: z.string(),
        itemCount: z.number(),
        doneCount: z.number().optional(),
        itemsPerMinute: z.number().nullable(),
        errors: z.array(
          z.object({ iterationId: id, message: z.string(), atItem: z.number() }).strict(),
        ),
        changes: z.array(z.strictObject({ label: z.string(), path: z.string() })),
      }),
    )
    .optional(),
  schedules: z
    .array(
      z.strictObject({
        id: entityId,
        instanceId: id,
        names: namesSchema,
        cadence: cadenceSchema,
        overlap: overlapSchema,
        pause: z.object({ pausedBy: id, pausedAt: z.string(), reason: z.string() }).nullable(),
        createdBy: id,
        since: z.string(),
      }),
    )
    .optional(),
  propertyDefinitions: z.array(propertyDefinitionSchema.omit({ isCatalogFact: true })).optional(),
  deletedPropertyKeys: z.array(id).optional(),
  taskRetention: z.strictObject({ days: z.number(), failedDays: z.number() }).optional(),
});
// Data the fake plugins answer from: the catalog's records and the like.
const fakesSchema = z.strictObject({
  // The backend's fakes read placement answers.
  custodyPlacements: objectMap(z.array(id)).optional(),
  // The backend's fakes read the custody fallback rules.
  custodyRules: z
    .array(
      z
        .object({
          custodyId: id,
          documentType: z.string().optional(),
          projectId: id.optional(),
          catalogId: z.string().optional(),
        })
        .strict(),
    )
    .optional(),
  // The backend's fakes read classification explanations by document type.
  materialLeaves: objectMap(z.strictObject({ categoryId: id, reason: z.string() })).optional(),
  // The backend's fakes read place names for periodical suggestions.
  moravianPlaces: z.array(z.string()).optional(),
  // The backend's fakes read catalog lookup records.
  catalogRecords: z
    .array(
      z
        .object({
          catalogId: id,
          title: z.string(),
          type: z.string(),
          units: z.array(z.string()).nullable(),
          identifiers: z.array(z.string()),
          shelfMarks: z.record(z.string(), z.string().nullable()),
          barcodes: z.record(z.string(), z.string().nullable()),
        })
        .strict(),
    )
    .optional(),
  // The backend's fakes read registry results for records VERA does not hold.
  registryAnswers: objectMap(
    z.array(z.strictObject({ registry: id, state: registryStateSchema, link: z.url().nullable() })),
  ).optional(),
  // The backend's fakes read catalog record prefixes and OPAC links.
  catalogBases: objectMap(
    z.strictObject({
      base: z.string(),
      opacUrl: z.url(),
      recordUrl: z.url().optional(),
      marcUrl: z.url().optional(),
    }),
  ).optional(),
  // Aleph's changes and sync answers name replaced catalog records.
  catalogReplacements: objectMap(id).optional(),
  // Aleph sync answers can drop catalog records.
  catalogDrops: z.array(id).optional(),
  // frontend/src/mocks/catalog.ts reads the mock catalog adapter's link name.
  catalogAdapter: z.strictObject({ name: z.string() }).optional(),
  // frontend/src/mocks/catalog.ts reads repairs by catalog ID.
  catalogRepairs: objectMap(z.array(z.string())).optional(),
  // The backend's fakes read the photo reader's returned sample.
  photo: z
    .strictObject({
      seen: z.string(),
      read: z.array(
        z.object({ label: z.string(), value: z.string(), confidence: z.number() }).strict(),
      ),
      best: z.string(),
      near: z.string(),
    })
    .optional(),
  // The backend's fakes read the catalog property source and tier.
  catalogReading: z
    .strictObject({
      source: z.strictObject({
        kind: z.literal("plugin"),
        instanceId: id,
        instanceName: z.string(),
      }),
      tier: z.number(),
    })
    .optional(),
  // BK4g: backend fake plugin answers for documents that have not been seeded as held records.
  ingest: objectMap(
    z.strictObject({
      registryRecords: z
        .array(
          z.strictObject({
            instanceId: id,
            identifiers: z.array(z.string()),
            rawState: z.string(),
            link: z.string().nullable(),
          }),
        )
        .optional(),
      properties: z
        .array(
          z.strictObject({
            key: z.string(),
            value: z.unknown(),
            tier: z.number(),
            instanceId: id,
          }),
        )
        .optional(),
      defects: z
        .array(
          z.strictObject({
            instanceId: id,
            rule: z.string(),
            field: z.string(),
            detail: z.string(),
          }),
        )
        .optional(),
      restriction: z
        .strictObject({
          rule: z.string(),
          forbidden: z.boolean(),
          until: z.string().nullable(),
          why: z.string(),
          publicText: namesSchema.optional(),
        })
        .nullable()
        .optional(),
      // Each kind is named only when a test seed makes it fail.
      faults: z
        .partialRecord(
          z.enum(["registry", "propertySource", "validation", "restriction", "listGenerator"]),
          z.enum(["unavailable", "malformed", "timeout"]),
        )
        .optional(),
    }),
  ).optional(),
  // frontend/src/mocks/list-generation.ts reads recommendation reasons.
  advisorReasons: objectMap(z.string()).optional(),
  // BK7b: one page of proposed items per harvest call.
  harvests: objectMap(z.array(z.array(proposalItemSchema))).optional(),
  // frontend/src/mocks/messages.ts and watchlist-channels.ts read account handles.
  slackHandles: objectMap(z.string()).optional(),
  // frontend/src/mocks/messages.ts reads the Slack workspace name.
  slackWorkspace: z.string().optional(),
  // The backend loader reads these accounts into fake_identity_accounts.
  identityAccounts: objectMap(
    z.array(
      z
        .object({
          externalId: id,
          name: z.string(),
          email: z.string().nullable(),
          emailVerified: z.boolean(),
          claims: z.array(z.string()),
        })
        .strict(),
    ),
  ).optional(),
});
const installationIntentionSchema = intentionSchema.extend({
  countsFrom: z.union([z.literal("installation"), z.iso.date()]),
});
const seedShape = {
  name: z.string().min(1),
  // Child rows append or replace by id; keyed collections and fakes merge by key, with child values winning.
  extends: z.string().optional(),
  now: z.iso.datetime(),
  shippedPlugins: z.array(shippedPlugin).optional(),
  installationIntentions: z.array(installationIntentionSchema).optional(),
  installationWatchlists: z.array(seedWatchlist).optional(),
  installationPropertyDefinitions: z
    .array(propertyDefinitionSchema.omit({ isCatalogFact: true }))
    .optional(),
  collections: seedCollections,
  fakes: fakesSchema.optional(),
  faults: z
    .partialRecord(
      z.enum(["deliveryChannel"]),
      z.strictObject({
        unavailableInstances: z.array(id).optional(),
        rejectedRecipients: z.array(z.string()).optional(),
        unreachableHosts: z.array(z.string()).optional(),
      }),
    )
    .optional(),
};
export const seedSchema = z.strictObject(seedShape);
export const seedPatchSchema = z.strictObject({
  name: z.string().min(1).optional(),
  // Child rows append or replace by id; keyed collections and fakes merge by key, with child values winning.
  extends: z.string().optional(),
  now: z.iso.datetime().optional(),
  shippedPlugins: z.array(shippedPlugin).optional(),
  installationIntentions: z.array(installationIntentionSchema).optional(),
  installationWatchlists: z.array(seedWatchlist).optional(),
  installationPropertyDefinitions: z
    .array(propertyDefinitionSchema.omit({ isCatalogFact: true }))
    .optional(),
  collections: seedCollections.partial().optional(),
  fakes: fakesSchema.partial().optional(),
  faults: seedShape.faults,
});
export type Seed = z.infer<typeof seedSchema>;
