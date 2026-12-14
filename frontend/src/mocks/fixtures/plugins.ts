// Plugins' implementations and instances ([PLG-model]): every instance other records name, in one
// place, with its configuration,
// VERA's settings on it and when it last ran. The Identity instances carry the login page's
// label and order, the default role and the claim mappings ([ACCESS-mapping-at-login]); each
// Custody rule the
// custody it picks; the Message and Classifier instances their order. The two
// classifiers are not in the demo (the kind is new on 2026-10-07). A run still on Tasks says when
// an instance last ran; `lastRunAt` holds it for those whose runs are not there.
// Also the packages the mock "reads" when one is uploaded, by file name: the next version of an
// implementation, with what it adds and retires, and two new implementations, one built against
// a contract VERA does not run.

import type { InstanceSettings, PluginVersion } from "@vera/contract/plugins";
import type { StoredPluginImplementation, StoredPluginInstance } from "@vera/domain/plugin-store";
import type { ConfigField, Declarations, PluginKind, PluginTrigger } from "@vera/domain/plugins";
import { configFieldSchema } from "@vera/domain/plugins";
import seedBase from "../../../../seeds/base.json";

export type { StoredPluginImplementation, StoredPluginInstance } from "@vera/domain/plugin-store";

export const KRAMERIUS_REGISTRY_INSTANCE_NAME = "MZK Kramerius";
export const RDCZ_REGISTRY_INSTANCE_NAME = "RDCZ production";

import pluginAlephOaiCatalogAdapter from "../../../../backend/plugins/aleph-oai-catalog-adapter/src/main/resources/META-INF/vera-plugin.json";
import pluginCsvExport from "../../../../backend/plugins/csv-export/src/main/resources/META-INF/vera-plugin.json";
import pluginEntryLink from "../../../../backend/plugins/entry-link/src/main/resources/META-INF/vera-plugin.json";
import pluginJqCustody from "../../../../backend/plugins/jq-custody/src/main/resources/META-INF/vera-plugin.json";
import pluginJqRestriction from "../../../../backend/plugins/jq-restriction/src/main/resources/META-INF/vera-plugin.json";
import pluginKrameriusRegistry from "../../../../backend/plugins/kramerius-registry/src/main/resources/META-INF/vera-plugin.json";
import pluginLocalAccounts from "../../../../backend/plugins/local-accounts/src/main/resources/META-INF/vera-plugin.json";
import pluginMailtoMessage from "../../../../backend/plugins/mailto-message/src/main/resources/META-INF/vera-plugin.json";
import pluginMarcComparator from "../../../../backend/plugins/marc-comparator/src/main/resources/META-INF/vera-plugin.json";
import pluginMaterialType from "../../../../backend/plugins/material-type/src/main/resources/META-INF/vera-plugin.json";
import pluginOidcIdentity from "../../../../backend/plugins/oidc-identity/src/main/resources/META-INF/vera-plugin.json";
import pluginPriorityThenMix from "../../../../backend/plugins/priority-then-mix/src/main/resources/META-INF/vera-plugin.json";
import pluginShelfMarkToSize from "../../../../backend/plugins/shelf-mark-to-size/src/main/resources/META-INF/vera-plugin.json";
import pluginSmtpMailer from "../../../../backend/plugins/smtp-mailer/src/main/resources/META-INF/vera-plugin.json";
import pluginXlsxExport from "../../../../backend/plugins/xlsx-export/src/main/resources/META-INF/vera-plugin.json";
import fakeAlephCatalogAdapter from "../../../../backend/testing/fakes/aleph-catalog-adapter/src/main/resources/META-INF/vera-plugin.json";
import fakeBarcodeReader from "../../../../backend/testing/fakes/barcode-reader/src/main/resources/META-INF/vera-plugin.json";
import fakeCatalogValidity from "../../../../backend/testing/fakes/catalog-validity/src/main/resources/META-INF/vera-plugin.json";
import fakeCopyrightRule from "../../../../backend/testing/fakes/copyright-rule/src/main/resources/META-INF/vera-plugin.json";
import fakeCoverRecognition from "../../../../backend/testing/fakes/cover-recognition/src/main/resources/META-INF/vera-plugin.json";
import fakeEntryLink from "../../../../backend/testing/fakes/entry-link/src/main/resources/META-INF/vera-plugin.json";
import fakeHarvesterKramerius from "../../../../backend/testing/fakes/harvester-kramerius/src/main/resources/META-INF/vera-plugin.json";
import fakeHarvesterPeriodicalGaps from "../../../../backend/testing/fakes/harvester-periodical-gaps/src/main/resources/META-INF/vera-plugin.json";
import fakeHttpWebhook from "../../../../backend/testing/fakes/http-webhook/src/main/resources/META-INF/vera-plugin.json";
import fakeJqCustody from "../../../../backend/testing/fakes/jq-custody/src/main/resources/META-INF/vera-plugin.json";
import fakeKrameriusRegistry from "../../../../backend/testing/fakes/kramerius-registry/src/main/resources/META-INF/vera-plugin.json";
import fakeLanguageCheck from "../../../../backend/testing/fakes/language-check/src/main/resources/META-INF/vera-plugin.json";
import fakeLocalAccounts from "../../../../backend/testing/fakes/local-accounts/src/main/resources/META-INF/vera-plugin.json";
import fakeMailgunMailer from "../../../../backend/testing/fakes/mailgun-mailer/src/main/resources/META-INF/vera-plugin.json";
import fakeMailtoMessage from "../../../../backend/testing/fakes/mailto-message/src/main/resources/META-INF/vera-plugin.json";
import fakeMaterialType from "../../../../backend/testing/fakes/material-type/src/main/resources/META-INF/vera-plugin.json";
import fakeOidcIdentity from "../../../../backend/testing/fakes/oidc-identity/src/main/resources/META-INF/vera-plugin.json";
import fakePageCountPredictor from "../../../../backend/testing/fakes/page-count-predictor/src/main/resources/META-INF/vera-plugin.json";
import fakePlaceOfPublication from "../../../../backend/testing/fakes/place-of-publication/src/main/resources/META-INF/vera-plugin.json";
import fakePriorityFirst from "../../../../backend/testing/fakes/priority-first/src/main/resources/META-INF/vera-plugin.json";
import fakePublicationDetector from "../../../../backend/testing/fakes/publication-detector/src/main/resources/META-INF/vera-plugin.json";
import fakeRdczRegistry from "../../../../backend/testing/fakes/rdcz-registry/src/main/resources/META-INF/vera-plugin.json";
import fakeSftpDrop from "../../../../backend/testing/fakes/sftp-drop/src/main/resources/META-INF/vera-plugin.json";
import fakeShelfAdvisor from "../../../../backend/testing/fakes/shelf-advisor/src/main/resources/META-INF/vera-plugin.json";
import fakeSlackBotMessage from "../../../../backend/testing/fakes/slack-bot-message/src/main/resources/META-INF/vera-plugin.json";
import fakeSlackMessage from "../../../../backend/testing/fakes/slack-message/src/main/resources/META-INF/vera-plugin.json";
import fakeSlackNotifier from "../../../../backend/testing/fakes/slack-notifier/src/main/resources/META-INF/vera-plugin.json";
import fakeSmtpMailer from "../../../../backend/testing/fakes/smtp-mailer/src/main/resources/META-INF/vera-plugin.json";

// June 2026, in the library's own time.
function june(day: number, hours: number, minutes: number): Date {
  return new Date(2026, 5, day, hours, minutes);
}

const noDeclarations: Declarations = {
  properties: [],
  identifierTypes: [],
  rawStates: [],
  rules: [],
  agent: null,
  generatorClass: null,
  channelInterface: null,
  operations: [],
  loginEntry: null,
};

const installedDescriptorFiles = [
  pluginAlephOaiCatalogAdapter,
  pluginCsvExport,
  pluginEntryLink,
  pluginJqCustody,
  pluginJqRestriction,
  pluginKrameriusRegistry,
  pluginLocalAccounts,
  pluginMailtoMessage,
  pluginMarcComparator,
  pluginMaterialType,
  pluginOidcIdentity,
  pluginPriorityThenMix,
  pluginShelfMarkToSize,
  pluginSmtpMailer,
  pluginXlsxExport,
];
const fakeDescriptorFiles = [
  fakeAlephCatalogAdapter,
  fakeBarcodeReader,
  fakeCatalogValidity,
  fakeCopyrightRule,
  fakeCoverRecognition,
  fakeEntryLink,
  fakeHarvesterKramerius,
  fakeHarvesterPeriodicalGaps,
  fakeHttpWebhook,
  fakeJqCustody,
  fakeKrameriusRegistry,
  fakeLanguageCheck,
  fakeLocalAccounts,
  fakeMailgunMailer,
  fakeMailtoMessage,
  fakeMaterialType,
  fakeOidcIdentity,
  fakePageCountPredictor,
  fakePlaceOfPublication,
  fakePriorityFirst,
  fakePublicationDetector,
  fakeRdczRegistry,
  fakeSftpDrop,
  fakeShelfAdvisor,
  fakeSlackBotMessage,
  fakeSlackMessage,
  fakeSlackNotifier,
  fakeSmtpMailer,
];

const fieldsByImplementation = new Map<string, Map<string, ConfigField>>();
for (const descriptor of installedDescriptorFiles) {
  const fields = fieldsByImplementation.get(descriptor.implementation) ?? new Map();
  for (const field of descriptor.configFields ?? []) fields.set(field.key, field);
  fieldsByImplementation.set(descriptor.implementation, fields);
}
for (const descriptor of fakeDescriptorFiles) {
  const fields = fieldsByImplementation.get(descriptor.implementation) ?? new Map();
  for (const field of descriptor.configFields ?? []) {
    if (!fields.has(field.key)) fields.set(field.key, field);
  }
  fieldsByImplementation.set(descriptor.implementation, fields);
}

const seededFieldsByImplementation = new Map<string, Map<string, ConfigField>>(
  seedBase.collections.pluginImplementations.map((implementation) => [
    implementation.id,
    new Map(
      implementation.versions[0]?.configFields.map((field) => [
        field.key,
        configFieldSchema.parse(field),
      ]) ?? [],
    ),
  ]),
);

function fields(implementationId: string, ...keys: readonly string[]): ConfigField[] {
  const descriptor = installedDescriptorFiles.find(
    (candidate) => candidate.implementation === implementationId,
  );
  if (descriptor !== undefined) {
    return (descriptor.configFields ?? []).map((field) => configFieldSchema.parse(field));
  }
  const descriptorFields = fieldsByImplementation.get(implementationId);
  const seededFields = seededFieldsByImplementation.get(implementationId);
  return keys.flatMap((source) => {
    const key = source.replace(/[ *?]/g, "");
    const descriptorField = descriptorFields?.get(key) ?? seededFields?.get(key);
    if (!descriptorField) return [];
    return {
      key,
      label: descriptorField.label,
      help: descriptorField.help,
      ...(descriptorField.type === undefined ? {} : { type: descriptorField.type }),
      ...(descriptorField.reference === undefined ? {} : { reference: descriptorField.reference }),
      ...(descriptorField.columns === undefined ? {} : { columns: descriptorField.columns }),
      ...(descriptorField.options === undefined ? {} : { options: descriptorField.options }),
      ...(descriptorField.input === undefined ? {} : { input: descriptorField.input }),
      isSecret: source.endsWith("*"),
      isRequired: !source.endsWith("?"),
    };
  });
}

interface VersionSource {
  readonly version: string;
  // The plugin API the version was built against; 1.0 unless it says otherwise.
  readonly contractVersion?: string;
  readonly maxInstances?: number | null;
  readonly installedAt: string;
  readonly triggers: readonly PluginTrigger[];
  readonly declares?: Partial<Declarations>;
  // A key ending in `*` is a secret, in `?` optional.
  readonly fields: readonly string[];
}

function versionOf(source: VersionSource, implementationId: string): PluginVersion {
  const descriptor = installedDescriptorFiles.find(
    (candidate) => candidate.implementation === implementationId,
  );
  return {
    version: source.version,
    contractVersion: descriptor?.contractVersion ?? source.contractVersion ?? "1.0",
    maxInstances: source.maxInstances ?? null,
    signer: "Moravská zemská knihovna v Brně",
    installedAt: source.installedAt,
    installedBy: "00000001-0000-7000-8000-000000000003",
    triggers: [...(descriptor?.triggers ?? source.triggers)] as PluginVersion["triggers"],
    declares: (descriptor?.declares ?? {
      ...noDeclarations,
      ...source.declares,
    }) as PluginVersion["declares"],
    configFields: fields(implementationId, ...source.fields),
  };
}

function implementation(
  id: string,
  name: string,
  kind: PluginKind,
  description: string,
  ...versions: readonly VersionSource[]
): StoredPluginImplementation {
  const legacyDescriptorSlugs: Readonly<Record<string, string>> = {
    "cz.mzk.vera.aleph-catalog-adapter": "aleph-catalog-adapter",
    "cz.mzk.vera.rdczregistry": "rdczregistry",
    "cz.mzk.vera.issnharvester": "issnharvester",
    "cz.mzk.vera.catalog-validity": "catalog-validity",
    "cz.mzk.vera.language-check": "language-check",
    "cz.mzk.vera.mailgun-mailer": "mailgun-mailer",
    "cz.mzk.vera.copyright-rule": "copyright-rule",
    "cz.mzk.vera.kramerius-harvester": "kramerius-harvester",
    "cz.mzk.vera.kramerius-publication-detector": "kramerius-publication-detector",
  };
  const slug =
    legacyDescriptorSlugs[id] ?? name.replace(/([a-z0-9])([A-Z])/g, "$1-$2").toLowerCase();
  return {
    id,
    descriptorId: `cz.mzk.vera.${slug}`,
    name,
    kind,
    description,
    versions: versions.map((source) => ({
      ...versionOf(source, id),
      signer:
        id === "cz.mzk.vera.kramerius-registry" || id === "cz.mzk.vera.catalog-validity"
          ? "VERA test plugin"
          : "Moravská zemská knihovna v Brně",
    })),
  };
}

const catalogTriggers = ["OnProposal", "OnIngest", "OnSchedule", "OnDemand"] as const;
const registryTriggers = ["OnProposal", "OnIngest", "OnSchedule"] as const;

export const pluginImplementations: readonly StoredPluginImplementation[] = [
  implementation(
    "cz.mzk.vera.aleph-catalog-adapter",
    "AlephOaiCatalogAdapter",
    "CatalogAdapter",
    "Connects to live MZK Aleph.",
    {
      version: "2.4.1",
      installedAt: "2026-01-15",
      triggers: catalogTriggers,
      declares: {
        properties: [
          { key: "page_count", tier: 50 },
          { key: "material_type", tier: 50 },
          { key: "shelf_mark", tier: 50 },
          { key: "title", tier: 50 },
          { key: "unit_enumeration", tier: 50 },
        ],
        identifierTypes: ["NBN", "ISSN", "ISBN", "Shelf mark"],
        operations: ["readLink", "search"],
      },
      fields: ["base_url", "protocol", "timeout", "search?"],
    },
  ),
  implementation(
    "cz.mzk.vera.kramerius-registry",
    "KrameriusRegistry",
    "Registry",
    "Asks a Kramerius instance whether a record is already published.",
    {
      version: "1.8.0",
      installedAt: "2026-01-15",
      triggers: registryTriggers,
      declares: {
        rawStates: [
          { raw: "published", state: "Published", isExistingCopy: true },
          { raw: "(absent)", state: "NotFound", isExistingCopy: false },
        ],
      },
      fields: ["base_url", "link"],
    },
  ),
  implementation(
    "cz.mzk.vera.rdczregistry",
    "RdczRegistry",
    "Registry",
    "Reports what other libraries plan and hold in the national digitization registry.",
    {
      version: "1.2.3",
      installedAt: "2026-01-15",
      triggers: registryTriggers,
      declares: {
        rawStates: [
          { raw: "Planned", state: "Planned", isExistingCopy: false },
          { raw: "InProgress", state: "InProgress", isExistingCopy: false },
          { raw: "Digitized", state: "Digitized", isExistingCopy: true },
          { raw: "Revision", state: null, isExistingCopy: false },
        ],
      },
      fields: ["base_url", "link"],
    },
  ),
  implementation(
    "cz.mzk.vera.page-count-predictor",
    "PageCountPredictor",
    "PropertySource",
    "Estimates an extent from material type, year and format when no catalogue extent exists.",
    {
      version: "0.9.2",
      installedAt: "2026-03-03",
      triggers: ["OnIngest", "OnRecordChange", "OnSchedule"],
      declares: { properties: [{ key: "page_count", tier: 20 }] },
      fields: ["model", "min_confidence"],
    },
  ),
  implementation(
    "cz.mzk.vera.issnharvester",
    "PeriodicalGaps",
    "Harvester",
    "Finds missing volumes of periodicals partly digitized in Kramerius.",
    {
      version: "1.0.4",
      installedAt: "2026-04-11",
      triggers: ["OnSchedule", "OnDemand"],
      declares: {
        identifierTypes: ["ISSN"],
        agent: { name: "Periodical gaps", entryPoint: "proposals" },
      },
      fields: ["region", "since", "max"],
    },
  ),
  implementation(
    "cz.mzk.vera.kramerius-harvester",
    "DnntoFromSdnnt",
    "Harvester",
    "Finds documents with DNNTO in SDNNT that no library has digitized.",
    {
      version: "1.0.0",
      installedAt: "2026-01-15",
      triggers: ["OnSchedule", "OnDemand"],
      declares: {
        identifierTypes: ["Catalog ID"],
        agent: { name: "Kramerius sweep", entryPoint: "additions" },
      },
      fields: ["base_url", "since", "max"],
    },
  ),
  implementation(
    "cz.mzk.vera.catalog-validity",
    "MarcComparator",
    "Validation",
    "Validates a record against SKC and ČNB through the MARC comparator application.",
    {
      version: "3.1.0",
      installedAt: "2026-01-15",
      triggers: ["OnIngest", "OnRecordChange", "OnSchedule", "OnDemand"],
      declares: {
        rules: [
          { code: "R03", label: { en: "title well-formed", cs: "název má správný tvar" } },
          { code: "R07", label: { en: "publication year resolvable", cs: "rok vydání lze určit" } },
          {
            code: "R11",
            label: {
              en: "extent matches what was delivered",
              cs: "rozsah odpovídá dodanému dokumentu",
            },
            reads: ["page_count"],
          },
        ],
      },
      fields: ["severity", "rules"],
    },
  ),
  implementation(
    "cz.mzk.vera.language-check",
    "FieldsCompleteness",
    "Validation",
    "Checks required fields for each issuance type.",
    {
      version: "1.0.0",
      installedAt: "2026-06-02",
      triggers: ["OnIngest", "OnRecordChange", "OnSchedule", "OnDemand"],
      declares: {
        rules: [{ code: "R01", label: { en: "language recorded", cs: "jazyk je zaznamenán" } }],
      },
      fields: ["severity"],
    },
  ),
  implementation(
    "cz.mzk.vera.copyright-rule",
    "ForbiddenByRecordValue",
    "Restriction",
    "Forbids digitizing when a field or subfield holds a given value.",
    {
      version: "1.0.0",
      installedAt: "2026-06-10",
      triggers: ["OnProposal", "OnIngest", "OnRecordChange", "OnSchedule"],
      declares: {
        rules: [
          {
            code: "C70",
            label: {
              en: "author or editor died less than 70 years ago",
              cs: "autor nebo editor zemřel před méně než 70 lety",
            },
          },
          {
            code: "C-UNK",
            label: {
              en: "no death date and published after 1900",
              cs: "bez data úmrtí a vydáno po roce 1900",
            },
          },
        ],
      },
      fields: ["years", "unknown_after", "authority"],
    },
  ),
  implementation(
    "cz.mzk.vera.jq-custody",
    "JqCustody",
    "Custody",
    "Evaluates one jq condition over the proposal as JSON; when it holds, the proposal is in the custody the instance picks.",
    {
      version: "1.0.0",
      installedAt: "2026-06-23",
      triggers: ["OnProposal", "OnRecordChange"],
      fields: ["expr"],
    },
  ),
  implementation(
    "cz.mzk.vera.jq-restriction",
    "JqRestriction",
    "Restriction",
    "Forbids digitizing when a jq condition matches a document and its properties.",
    {
      version: "1.0.0",
      installedAt: "2026-12-10",
      triggers: ["OnProposal", "OnRecordChange"],
      fields: [
        "condition",
        "public_text_cs?",
        "public_text_en?",
        "internal_text_cs",
        "internal_text_en",
        "rule?",
      ],
    },
  ),
  implementation(
    "cz.mzk.vera.barcode-reader",
    "BarcodeReader",
    "Input",
    "Reads EAN-13 (ISBN), ISSN and library barcodes from the device camera. A hardware scanner needs no plugin — it types like a keyboard.",
    {
      version: "0.8.1",
      installedAt: "2026-02-04",
      triggers: ["OnDemand"],
      declares: {
        identifierTypes: ["ISBN", "ISSN", "Barcode"],
        operations: ["readBarcode"],
      },
      fields: ["formats", "beep"],
    },
  ),
  implementation(
    "cz.mzk.vera.cover-recognition",
    "CoverRecognition",
    "Input",
    "Reads a photo of a cover, title page or catalog card — identifiers, and the text itself (title, author, place, year, shelf mark) — and matches it to catalog records.",
    {
      version: "0.3.0",
      installedAt: "2026-09-10",
      triggers: ["OnDemand"],
      declares: {
        identifierTypes: ["ISBN", "ISSN", "NBN"],
        operations: ["readPhoto"],
      },
      fields: ["engine", "lang", "match"],
    },
  ),
  implementation(
    "cz.mzk.vera.priority-then-mix",
    "PriorityThenMix",
    "ListGenerator",
    "Fills each category to its share, highest priority first, then the oldest ask. Deterministic.",
    {
      version: "1.2.0",
      installedAt: "2026-01-15",
      triggers: ["OnDemand"],
      declares: { generatorClass: "RuleBased" },
      fields: ["overfill?", "order"],
    },
  ),
  implementation(
    "cz.mzk.vera.shelf-advisor",
    "ShelfAdvisor",
    "ListGenerator",
    "A model reads the pool and proposes a list, giving its own reason for every pick. Not deterministic.",
    {
      version: "0.4.0",
      installedAt: "2026-09-01",
      triggers: ["OnDemand"],
      declares: { generatorClass: "AiBased" },
      fields: ["model", "overfill?"],
    },
  ),
  implementation(
    "cz.mzk.vera.oidc-identity",
    "OidcIdentity",
    "Identity",
    "Logs in through an OpenID Connect provider — Keycloak, or any other.",
    {
      version: "2.2.0",
      installedAt: "2026-01-15",
      triggers: ["OnLogin"],
      declares: { loginEntry: "Redirect" },
      fields: ["issuer", "client", "client_secret*"],
    },
  ),
  implementation(
    "cz.mzk.vera.local-accounts",
    "LocalAccounts",
    "Identity",
    "Usernames and passwords kept by VERA — for people with no institutional account.",
    {
      version: "1.0.0",
      contractVersion: "1.0",
      maxInstances: 1,
      installedAt: "2026-01-15",
      triggers: ["OnLogin"],
      declares: { loginEntry: "Form" },
      fields: ["signup", "password_min", "mail_channel"],
    },
  ),
  // PLG-kinds: Link and Publication detector (decided 2026-10-15, not in the demo).
  implementation(
    "cz.mzk.vera.kramerius-link",
    "KrameriusLink",
    "Link",
    "Reads a Kramerius PID or viewer address and gives the item's canonical link there.",
    { version: "1.0.0", installedAt: "2026-10-16", triggers: ["OnDemand"], fields: ["base_url"] },
  ),
  implementation(
    "cz.mzk.vera.kramerius-publication-detector",
    "Kramerius72XPublicationDetector",
    "PublicationDetector",
    "Detects publications from Kramerius 72X fields.",
    {
      version: "1.0.0",
      installedAt: "2026-10-16",
      triggers: ["OnSchedule", "OnDemand"],
      fields: ["base_url", "since?"],
    },
  ),
  // DOC-identifiers: built in, one instance per identifier type.
  implementation(
    "cz.mzk.vera.pattern",
    "Pattern",
    "Identifier",
    "Recognises one identifier type by a regular expression after normalising the value, with an optional checksum, and names the type in each language.",
    {
      version: "1.0.0",
      installedAt: "2026-01-15",
      triggers: ["OnDemand"],
      fields: ["type", "label_en", "label_cs", "pattern", "normalisation?", "checksum?"],
    },
  ),
  implementation(
    "cz.mzk.vera.mailto-message",
    "MailtoMessage",
    "Message",
    "Opens the person's mail client with the recipients, subject and a link back filled in.",
    { version: "1.0.0", installedAt: "2026-06-24", triggers: ["OnDemand"], fields: ["cc_sender"] },
  ),
  implementation(
    "cz.mzk.vera.slack-message",
    "SlackMessage",
    "Message",
    "Opens a Slack DM, or a group DM, with the recipients — a deep link with the text pre-filled.",
    {
      version: "0.5.0",
      installedAt: "2026-06-24",
      triggers: ["OnDemand"],
      fields: ["workspace", "handle"],
    },
  ),
  implementation(
    "cz.mzk.vera.slack-bot-message",
    "SlackBotMessage",
    "Message",
    "Posts a direct message to reachable Slack recipients.",
    {
      version: "1.0.0",
      installedAt: "2026-10-30",
      triggers: ["OnDemand"],
      fields: ["workspace", "handle"],
    },
  ),
  implementation(
    "cz.mzk.vera.smtp-mailer",
    "SmtpMailer",
    "DeliveryChannel",
    "Sends mail through an SMTP server.",
    {
      version: "1.1.0",
      installedAt: "2026-01-15",
      triggers: ["OnEvent"],
      declares: { channelInterface: "Email", takesFiles: true, personReach: { by: "email" } },
      fields: ["host", "port", "from", "tls"],
    },
  ),
  implementation(
    "cz.mzk.vera.mailgun-mailer",
    "GmailAccountMailer",
    "DeliveryChannel",
    "Sends mail through the Gmail API with a send-only OAuth2 client.",
    {
      version: "0.6.2",
      installedAt: "2026-05-02",
      triggers: ["OnEvent"],
      declares: { channelInterface: "Email", personReach: { by: "email" } },
      fields: ["domain", "region", "from", "api_key*"],
    },
  ),
  implementation(
    "cz.mzk.vera.slack-notifier",
    "SlackNotifier",
    "DeliveryChannel",
    "Posts to a Slack channel as a bot.",
    {
      version: "1.0.3",
      installedAt: "2026-06-03",
      triggers: ["OnEvent"],
      declares: { channelInterface: "Chat", personReach: { by: "claim", claim: "slack_id" } },
      fields: ["workspace", "bot", "token*"],
    },
  ),
  implementation(
    "cz.mzk.vera.http-webhook",
    "HttpWebhook",
    "DeliveryChannel",
    "POSTs the event as JSON, signed with a shared secret.",
    {
      version: "2.0.1",
      installedAt: "2026-01-15",
      triggers: ["OnEvent"],
      declares: { channelInterface: "Webhook" },
      fields: ["timeout", "sign", "secret*"],
    },
  ),
  implementation(
    "cz.mzk.vera.sftp-drop",
    "SftpDrop",
    "DeliveryChannel",
    "Writes a file to an SFTP folder.",
    {
      version: "1.0.0",
      installedAt: "2026-03-01",
      triggers: ["OnEvent"],
      declares: { channelInterface: "File" },
      fields: ["host", "user", "key", "format"],
    },
  ),
  implementation(
    "cz.mzk.vera.place-of-publication",
    "PlaceOfPublication",
    "Classifier",
    "Suggests the regional line for a periodical published in a Moravian place.",
    { version: "1.0.0", installedAt: "2026-10-07", triggers: ["OnProposal"], fields: ["places"] },
  ),
  implementation(
    "cz.mzk.vera.material-type",
    "MaterialType",
    "Classifier",
    "Suggests a leaf by material type: periodicals and maps; a monograph needs its period.",
    {
      version: "1.1.0",
      contractVersion: "1.0",
      installedAt: "2026-10-07",
      triggers: ["OnProposal"],
      fields: ["table"],
    },
  ),
  implementation(
    "cz.mzk.vera.entry-link",
    "EntryLink",
    "Input",
    "Lets an outside portal link into Propose with an item filled in (ACT-entry-link).",
    {
      version: "1.0.0",
      installedAt: "2026-10-29",
      triggers: ["OnDemand"],
      fields: ["allowed_origins"],
      declares: { operations: ["entry"] },
    },
  ),
  implementation(
    "cz.mzk.vera.shelf-mark-recognition",
    "ShelfMarkRecognition",
    "Input",
    "Recognises shelf marks on spines.",
    {
      version: "1.0.0",
      installedAt: "2026-06-02",
      triggers: ["OnDemand"],
      declares: { operations: ["readPhoto"] },
      fields: [],
    },
  ),
  implementation(
    "cz.mzk.vera.catalog-card-recognition",
    "CatalogCardRecognition",
    "Input",
    "Recognises catalog cards.",
    {
      version: "1.0.0",
      installedAt: "2026-06-02",
      triggers: ["OnDemand"],
      declares: { operations: ["readPhoto"] },
      fields: [],
    },
  ),
  implementation(
    "cz.mzk.vera.dnnto-from-catalog",
    "DnntoFromCatalog",
    "Harvester",
    "Finds MZK records that could get the DNNTO licence if digitized.",
    {
      version: "1.0.0",
      installedAt: "2026-06-02",
      triggers: ["OnSchedule", "OnDemand"],
      fields: [],
    },
  ),
  implementation(
    "cz.mzk.vera.sftp-file",
    "SftpFile",
    "Harvester",
    "Finds new files in an SFTP directory (CSV or TXT).",
    {
      version: "1.0.0",
      installedAt: "2026-06-02",
      triggers: ["OnSchedule", "OnDemand"],
      fields: [],
    },
  ),
  implementation(
    "cz.mzk.vera.google-sheet",
    "GoogleSheet",
    "Harvester",
    "Finds new rows of a Google Sheet through a service account.",
    {
      version: "1.0.0",
      installedAt: "2026-06-02",
      triggers: ["OnSchedule", "OnDemand"],
      fields: [],
    },
  ),
  implementation(
    "cz.mzk.vera.xml-dump-catalog-adapter",
    "XmlDumpCatalogAdapter",
    "CatalogAdapter",
    "Reads a downloaded catalog dump refreshed on schedule; the reading's date is the dump's.",
    {
      version: "1.0.0",
      installedAt: "2026-06-02",
      triggers: catalogTriggers,
      fields: [],
    },
  ),
  implementation(
    "cz.mzk.vera.marc-extent-page-count",
    "MarcExtentPageCount",
    "PropertySource",
    "Parses page count from 300 $a.",
    {
      version: "1.0.0",
      installedAt: "2026-06-02",
      triggers: ["OnIngest", "OnRecordChange", "OnSchedule"],
      fields: [],
    },
  ),
  implementation(
    "cz.mzk.vera.sibling-volume-page-count",
    "SiblingVolumePageCount",
    "PropertySource",
    "Estimates periodical page count as the median of the title's volumes already digitized.",
    {
      version: "1.0.0",
      installedAt: "2026-06-02",
      triggers: ["OnIngest", "OnRecordChange", "OnSchedule"],
      fields: [],
    },
  ),
  implementation(
    "cz.mzk.vera.shelf-mark-to-size",
    "ShelfMarkToSize",
    "PropertySource",
    "Derives size from the shelf mark's prefix.",
    {
      version: "1.0.0",
      installedAt: "2026-06-02",
      triggers: ["OnIngest", "OnRecordChange", "OnSchedule"],
      fields: [],
    },
  ),
  implementation(
    "cz.mzk.vera.jq-property",
    "JqProperty",
    "PropertySource",
    "Reads any property by a jq expression over the record.",
    {
      version: "1.0.0",
      installedAt: "2026-06-02",
      triggers: ["OnIngest", "OnRecordChange", "OnSchedule"],
      fields: [],
    },
  ),
  implementation(
    "cz.mzk.vera.csv-export",
    "CsvExport",
    "ExportProfile",
    "Writes UTF-8 CSV files with a byte order mark.",
    {
      version: "1.0.0",
      installedAt: "2026-11-27",
      triggers: ["OnDemand"],
      declares: { exportRecords: ["documents", "requests", "validations", "tasks", "listMembers"] },
      fields: ["columns", "sortBy?"],
    },
  ),
  implementation(
    "cz.mzk.vera.xlsx-export",
    "XlsxExport",
    "ExportProfile",
    "Writes XLSX workbooks.",
    {
      version: "1.0.0",
      installedAt: "2026-11-27",
      triggers: ["OnDemand"],
      declares: { exportRecords: ["documents", "requests", "validations", "tasks", "listMembers"] },
      fields: ["columns", "sortBy?"],
    },
  ),
];

// ---------------------------------------------------------------- instances

interface InstanceSource {
  readonly id: string;
  readonly name: string;
  readonly implementationId: string;
  readonly configuration: Readonly<Record<string, string>>;
  readonly triggers: readonly PluginTrigger[];
  readonly settings?: InstanceSettings;
  readonly createdBy?: string;
  readonly createdAt: string;
  readonly lastRunAt: Date | null;
  readonly isPredefined?: boolean;
}

function instance(source: InstanceSource): StoredPluginInstance {
  const implementationOf = pluginImplementations.find(
    (candidate) => candidate.id === source.implementationId,
  );
  return {
    ...source,
    names: { cs: instanceCzechNames[source.name] ?? source.name, en: source.name },
    version: implementationOf?.versions[0]?.version ?? "1.0.0",
    isEnabled: true,
    settings: source.settings ?? null,
    createdBy: source.createdBy ?? "00000001-0000-7000-8000-000000000003",
    isDeleted: false,
  };
}

const instanceCzechNames: Record<string, string> = {
  "For scanning": "Pro skenování",
  Overview: "Přehled",
  "RDCZ production": "Produkce RDCZ",
  "Periodicals model": "Model periodik",
  "Monographs model": "Model monografií",
  "Moravian periodicals": "Moravská periodika",
  "MZK Kramerius sweep": "Sklizeň Krameria MZK",
  "Default ruleset": "Výchozí sada pravidel",
  "Language check": "Kontrola jazyka",
  "Czech copyright": "Česká autorská práva",
  Serials: "Periodika",
  "Printed 1800–1899": "Tisky 1800–1899",
  "Moravica project": "Projekt Moravica",
  Camera: "Fotoaparát",
  "OCR pilot": "Pilot OCR",
  "Priority, then age": "Nejdřív priorita, pak stáří",
  "Local accounts": "Místní účty",
  Email: "E-mail",
  "Mailgun — requesters": "Mailgun — žadatelé",
  Webhooks: "Webhooky",
  "Scan-ops SFTP": "Digitalizační operace SFTP",
  "Regional press": "Regionální tisk",
  "MZK Kramerius publications": "Publikace MZK Kramerius",
  "Material type": "Typ dokumentu",
  "Catalog ID": "ID katalogového záznamu",
  NBN: "ČNB",
  ISBN: "ISBN",
  ISSN: "ISSN",
  Barcode: "Čárový kód",
};

// DOC-identifiers: one predefined Pattern instance per type, with MZK's formats.
const identifierSources: readonly Pick<InstanceSource, "id" | "name" | "configuration">[] = [
  {
    id: "00000010-0000-7000-8000-000000000036",
    name: "Catalog ID",
    configuration: {
      type: "catalogId",
      label_en: "Catalog ID",
      label_cs: "Systémové číslo",
      pattern: "[A-Z]{3,4}\\d{2}-\\d{9}",
      normalisation: "trim,upperCase",
    },
  },
  {
    id: "00000010-0000-7000-8000-000000000037",
    name: "NBN",
    configuration: {
      type: "nbn",
      label_en: "NBN",
      label_cs: "ČNB",
      pattern: "[Cc][Nn][Bb]\\d{9}",
      normalisation: "trim",
    },
  },
  {
    id: "00000010-0000-7000-8000-000000000038",
    name: "ISBN",
    configuration: {
      type: "isbn",
      label_en: "ISBN",
      label_cs: "ISBN",
      pattern: "97[89]\\d{10}",
      normalisation: "trim,dropHyphens",
      checksum: "isbn13",
    },
  },
  {
    id: "00000010-0000-7000-8000-000000000039",
    name: "ISSN",
    configuration: {
      type: "issn",
      label_en: "ISSN",
      label_cs: "ISSN",
      pattern: "\\d{4}-\\d{3}[\\dX]",
      normalisation: "trim,upperCase",
      checksum: "issn",
    },
  },
  {
    id: "00000010-0000-7000-8000-000000000040",
    name: "Barcode",
    configuration: {
      type: "barcode",
      label_en: "Barcode",
      label_cs: "Čárový kód",
      pattern: "MZK-\\d{4}-\\d{6}",
      normalisation: "trim,upperCase",
    },
  },
];

export const pluginInstances: readonly StoredPluginInstance[] = [
  instance({
    id: "00000010-0000-7000-8000-000000000001",
    name: "MZK Aleph",
    implementationId: "cz.mzk.vera.aleph-catalog-adapter",
    configuration: {
      base_url: "aleph.mzk.cz",
      marc_url:
        "https://aleph.mzk.cz/F?func=direct&doc_number={number}&local_base={base}&format=999",
      opac_url: "https://vufind.mzk.cz",
      protocol: "REST",
      record_url: "https://vufind.mzk.cz/Record/{catalogId}",
      timeout: "30s",
    },
    triggers: ["OnDemand"],
    createdAt: "2026-01-15",
    lastRunAt: null,
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000002",
    name: "NKP Aleph",
    implementationId: "cz.mzk.vera.aleph-catalog-adapter",
    configuration: {
      base_url: "aleph.nkp.cz",
      opac_url: "https://aleph.nkp.cz",
      protocol: "Z39.50",
      timeout: "45s",
      search: "off",
    },
    triggers: ["OnDemand"],
    createdAt: "2026-01-15",
    lastRunAt: june(25, 10, 30),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000003",
    name: "VKOL Aleph",
    implementationId: "cz.mzk.vera.aleph-catalog-adapter",
    configuration: {
      base_url: "aleph.vkol.cz",
      opac_url: "https://aleph.vkol.cz",
      protocol: "REST",
      timeout: "30s",
    },
    triggers: ["OnDemand"],
    createdAt: "2026-02-20",
    lastRunAt: june(7, 10, 30),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000004",
    name: "MZK Kramerius",
    implementationId: "cz.mzk.vera.kramerius-registry",
    configuration: { base_url: "kramerius.mzk.cz", link: "content" },
    triggers: ["OnIngest"],
    createdAt: "2026-01-15",
    lastRunAt: null,
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000005",
    name: "RDCZ production",
    implementationId: "cz.mzk.vera.rdczregistry",
    configuration: { base_url: "registrdigitalizace.cz", link: "record" },
    triggers: ["OnIngest"],
    createdAt: "2026-01-15",
    lastRunAt: null,
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000006",
    name: "Periodicals model",
    implementationId: "cz.mzk.vera.page-count-predictor",
    configuration: { model: "periodical-v3", min_confidence: "0.6" },
    triggers: ["OnIngest"],
    createdBy: "00000001-0000-7000-8000-000000000002",
    createdAt: "2026-03-03",
    lastRunAt: june(21, 14, 12),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000007",
    name: "Monographs model",
    implementationId: "cz.mzk.vera.page-count-predictor",
    configuration: { model: "monograph-v1", min_confidence: "0.75" },
    triggers: ["OnIngest"],
    createdBy: "00000001-0000-7000-8000-000000000002",
    createdAt: "2026-03-03",
    lastRunAt: june(19, 9, 5),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000008",
    name: "Moravian periodicals",
    implementationId: "cz.mzk.vera.issnharvester",
    configuration: { region: "CZ-64", since: "1850", max: "50/run" },
    triggers: [],
    createdBy: "00000001-0000-7000-8000-000000000002",
    createdAt: "2026-04-11",
    lastRunAt: null,
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000029",
    name: "MZK Kramerius sweep",
    implementationId: "cz.mzk.vera.kramerius-harvester",
    configuration: { base_url: "kramerius.mzk.cz", since: "last run", max: "200/run" },
    triggers: [],
    createdAt: "2026-01-15",
    lastRunAt: june(25, 2, 0),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000009",
    name: "Default ruleset",
    implementationId: "cz.mzk.vera.catalog-validity",
    configuration: { severity: "blocking", rules: "R03,R07,R11" },
    triggers: ["OnIngest"],
    createdAt: "2026-01-15",
    lastRunAt: null,
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000010",
    name: "Language check",
    implementationId: "cz.mzk.vera.language-check",
    configuration: { severity: "advisory" },
    triggers: ["OnIngest"],
    createdAt: "2026-06-02",
    lastRunAt: june(25, 10, 38),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000028",
    name: "Czech copyright",
    implementationId: "cz.mzk.vera.copyright-rule",
    configuration: { years: "70", unknown_after: "1900", authority: "NKC" },
    triggers: ["OnProposal", "OnIngest"],
    createdAt: "2026-06-10",
    lastRunAt: june(21, 11, 2),
  }),
  // ACCESS-custody-by-plugins: one rule per custody, each a condition and the custody it picks.
  instance({
    id: "00000010-0000-7000-8000-000000000025",
    name: "Serials",
    implementationId: "cz.mzk.vera.jq-custody",
    configuration: { expr: '.document.type == "Periodical"' },
    triggers: ["OnProposal"],
    settings: { kind: "Custody", custodyId: "00000004-0000-7000-8000-000000000001" },
    createdAt: "2026-06-23",
    lastRunAt: june(25, 10, 20),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000034",
    name: "Printed 1800–1899",
    implementationId: "cz.mzk.vera.jq-custody",
    configuration: { expr: '.record.fields."260".c // "" | test("^18")' },
    triggers: ["OnProposal", "OnRecordChange"],
    settings: { kind: "Custody", custodyId: "00000004-0000-7000-8000-000000000002" },
    createdAt: "2026-06-23",
    lastRunAt: june(25, 10, 20),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000035",
    name: "Moravica project",
    implementationId: "cz.mzk.vera.jq-custody",
    configuration: { expr: '.request.project == "Moravica"' },
    triggers: ["OnProposal"],
    settings: { kind: "Custody", custodyId: "00000004-0000-7000-8000-000000000003" },
    createdAt: "2026-06-23",
    lastRunAt: june(25, 10, 20),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000012",
    name: "Camera",
    implementationId: "cz.mzk.vera.barcode-reader",
    configuration: { formats: "ean13,code128", beep: "on" },
    triggers: ["OnDemand"],
    createdAt: "2026-02-04",
    lastRunAt: june(25, 7, 40),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000013",
    name: "OCR pilot",
    implementationId: "cz.mzk.vera.cover-recognition",
    configuration: { engine: "tesseract", lang: "ces+deu+lat", match: "catalog" },
    triggers: ["OnDemand"],
    createdAt: "2026-09-10",
    lastRunAt: june(23, 10, 40),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000014",
    name: "Priority, then age",
    implementationId: "cz.mzk.vera.priority-then-mix",
    configuration: { overfill: "1" },
    triggers: ["OnDemand"],
    createdAt: "2026-01-15",
    lastRunAt: null,
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000015",
    name: "Pilot",
    implementationId: "cz.mzk.vera.shelf-advisor",
    configuration: { model: "vera-advisor-2", overfill: "1" },
    triggers: ["OnDemand"],
    createdAt: "2026-09-01",
    lastRunAt: june(22, 10, 15),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000022",
    name: "MZK Keycloak",
    implementationId: "cz.mzk.vera.oidc-identity",
    configuration: {
      issuer: "sso.mzk.cz/realms/mzk",
      client: "vera",
      client_secret: "kc-3f1d9a7e",
    },
    triggers: ["OnLogin"],
    settings: {
      kind: "Identity",
      labels: { cs: "Přihlásit se účtem MZK", en: "Log in with MZK account" },
      order: 1,
      userIdClaim: "preferred_username",
      defaultRoleId: null,
      matchByEmail: false,
      mappings: [
        { claim: "group mzk-staff", roleId: "staff" },
        { claim: "group mzk-curators", roleId: "curator" },
        { claim: "group mzk-digitization", roleId: "dig-curator" },
      ],
    },
    createdAt: "2026-01-15",
    lastRunAt: june(25, 10, 36),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000024",
    name: "Local accounts",
    implementationId: "cz.mzk.vera.local-accounts",
    configuration: {
      signup: "true",
      password_min: "12",
      mail_channel: "00000010-0000-7000-8000-000000000016",
    },
    triggers: ["OnLogin"],
    settings: {
      kind: "Identity",
      labels: { cs: "Přihlásit se účtem VERA", en: "Log in with a VERA account" },
      order: 3,
      userIdClaim: "username",
      defaultRoleId: "reader",
      matchByEmail: false,
      mappings: [],
    },
    createdAt: "2026-01-15",
    lastRunAt: june(25, 8, 40),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000041",
    name: "Google",
    implementationId: "cz.mzk.vera.oidc-identity",
    configuration: { issuer: "accounts.google.com", client: "vera-mzk", client_secret: "g-7c2e" },
    triggers: ["OnLogin"],
    settings: {
      kind: "Identity",
      labels: { cs: "Přihlásit se přes Google", en: "Log in with Google" },
      order: 4,
      userIdClaim: "sub",
      defaultRoleId: "reader",
      matchByEmail: true,
      mappings: [],
    },
    createdAt: "2026-10-29",
    lastRunAt: null,
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000042",
    name: "Seznam",
    implementationId: "cz.mzk.vera.oidc-identity",
    configuration: { issuer: "login.szn.cz", client: "vera-mzk", client_secret: "s-41b9" },
    triggers: ["OnLogin"],
    settings: {
      kind: "Identity",
      labels: { cs: "Přihlásit se přes Seznam", en: "Log in with Seznam" },
      order: 5,
      userIdClaim: "sub",
      defaultRoleId: "reader",
      matchByEmail: false,
      mappings: [],
    },
    createdAt: "2026-10-29",
    lastRunAt: null,
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000026",
    name: "Email",
    implementationId: "cz.mzk.vera.mailto-message",
    configuration: { cc_sender: "false" },
    triggers: ["OnDemand"],
    settings: { kind: "Message", order: 1 },
    createdAt: "2026-06-24",
    lastRunAt: null,
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000027",
    name: "MZK Slack",
    implementationId: "cz.mzk.vera.slack-message",
    configuration: { workspace: "mzk", handle: "claim slack_id" },
    triggers: ["OnDemand"],
    settings: { kind: "Message", order: 2 },
    createdAt: "2026-06-24",
    lastRunAt: null,
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000044",
    name: "MZK Slack bot",
    implementationId: "cz.mzk.vera.slack-bot-message",
    configuration: { workspace: "mzk", handle: "claim slack_id" },
    triggers: ["OnDemand"],
    settings: { kind: "Message", order: 3 },
    createdAt: "2026-10-30",
    lastRunAt: null,
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000016",
    name: "MZK SMTP",
    implementationId: "cz.mzk.vera.smtp-mailer",
    configuration: { host: "smtp.mzk.cz", port: "587", from: "vera@mzk.cz", tls: "starttls" },
    triggers: ["OnEvent"],
    createdAt: "2026-01-15",
    lastRunAt: june(25, 10, 20),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000017",
    name: "Mailgun — requesters",
    implementationId: "cz.mzk.vera.mailgun-mailer",
    configuration: {
      domain: "mg.mzk.cz",
      region: "eu",
      from: "noreply@mg.mzk.cz",
      api_key: "key-8c2e41b0",
    },
    triggers: ["OnEvent"],
    createdAt: "2026-05-02",
    lastRunAt: june(25, 10, 20),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000018",
    name: "MZK Slack",
    implementationId: "cz.mzk.vera.slack-notifier",
    configuration: { workspace: "mzk", bot: "vera", token: "xoxb-5521-vera" },
    triggers: ["OnEvent"],
    createdAt: "2026-06-03",
    lastRunAt: june(14, 9, 12),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000020",
    name: "Webhooks",
    implementationId: "cz.mzk.vera.http-webhook",
    configuration: { timeout: "10s", sign: "hmac-sha256", secret: "whsec-a90c" },
    triggers: ["OnEvent"],
    createdAt: "2026-01-15",
    lastRunAt: june(20, 13, 45),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000021",
    name: "Scan-ops SFTP",
    implementationId: "cz.mzk.vera.sftp-drop",
    configuration: { host: "scan-ops", user: "vera", key: "vera_rsa", format: "csv" },
    triggers: ["OnEvent"],
    createdBy: "00000001-0000-7000-8000-000000000002",
    createdAt: "2026-03-01",
    lastRunAt: new Date(2026, 4, 20, 7, 0),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000030",
    name: "Regional press",
    implementationId: "cz.mzk.vera.place-of-publication",
    configuration: { places: "morav,brn,ostrav,olomou,znojm,slovác" },
    triggers: ["OnProposal"],
    settings: { kind: "Classifier", order: 1 },
    createdAt: "2026-10-07",
    lastRunAt: june(24, 15, 10),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000032",
    name: "Digitální knihovna MZK",
    implementationId: "cz.mzk.vera.kramerius-link",
    configuration: { base_url: "https://www.digitalniknihovna.cz/mzk" },
    triggers: ["OnDemand"],
    createdAt: "2026-10-16",
    lastRunAt: null,
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000033",
    name: "MZK Kramerius publications",
    implementationId: "cz.mzk.vera.kramerius-publication-detector",
    configuration: { base_url: "https://kramerius.mzk.cz" },
    triggers: ["OnSchedule", "OnDemand"],
    createdAt: "2026-10-16",
    lastRunAt: null,
  }),
  // DOC-identifiers: MZK's formats, predefined, their order deciding detection.
  ...identifierSources.map((source, index) =>
    instance({
      ...source,
      implementationId: "cz.mzk.vera.pattern",
      triggers: ["OnDemand"],
      settings: { kind: "Identifier", order: index + 1 },
      createdAt: "2026-01-15",
      lastRunAt: null,
      isPredefined: true,
    }),
  ),
  instance({
    id: "00000010-0000-7000-8000-000000000031",
    name: "Material type",
    implementationId: "cz.mzk.vera.material-type",
    configuration: {
      table:
        "periodical->00000005-0000-7000-8000-000000000022\nmap->00000005-0000-7000-8000-000000000004",
    },
    triggers: ["OnProposal"],
    settings: { kind: "Classifier", order: 2 },
    createdAt: "2026-10-07",
    lastRunAt: june(24, 15, 10),
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000043",
    name: "Tlačítko digitalizovat",
    implementationId: "cz.mzk.vera.entry-link",
    configuration: {
      allowed_origins: "https://www.mzk.cz https://tlacitko.osdd.mzk.cz",
    },
    triggers: ["OnDemand"],
    createdAt: "2026-10-29",
    lastRunAt: null,
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000046",
    name: "For scanning",
    implementationId: "cz.mzk.vera.csv-export",
    configuration: {
      columns:
        "iteration.shelfMark->Shelf mark\ndocument.barcode->Barcode\ndocument.title->Title\ndocument.unit->Volume\niteration.pages->Pages",
      sortBy: "iteration.shelfMark",
    },
    settings: { kind: "ExportProfile", records: ["listMembers"] },
    triggers: ["OnDemand"],
    createdAt: "2026-11-27",
    lastRunAt: null,
  }),
  instance({
    id: "00000010-0000-7000-8000-000000000047",
    name: "Overview",
    implementationId: "cz.mzk.vera.xlsx-export",
    configuration: {
      columns:
        "document.title->Title\niteration.category->Category\niteration.priority->Priority\niteration.project->Project\niteration.status->Status\niteration.pages->Pages\nlist.number->List",
    },
    triggers: ["OnDemand"],
    createdAt: "2026-11-27",
    lastRunAt: null,
  }),
];

// ---------------------------------------------------------------- packages

// What the next version of an implementation declares beyond its newest, when one is uploaded.
export interface NextVersionChange {
  readonly declares?: Partial<Declarations>;
  readonly fields?: readonly string[];
}

export const nextVersionChanges: Readonly<Record<string, NextVersionChange>> = {
  // R11 retired: its approvals then cover nothing.
  "cz.mzk.vera.catalog-validity": {
    declares: {
      rules: [
        { code: "R03", label: { en: "title well-formed", cs: "název má správný tvar" } },
        { code: "R07", label: { en: "publication year resolvable", cs: "rok vydání lze určit" } },
        { code: "R12", label: { en: "shelf mark present", cs: "signatura je uvedena" } },
      ],
    },
  },
  "cz.mzk.vera.aleph-catalog-adapter": {
    fields: ["base_url", "protocol", "timeout", "search?", "retries?"],
  },
};

// Packages of implementations VERA does not have yet, by the name in the file.
export interface NewPackage {
  readonly name: string;
  readonly kind: PluginKind;
  readonly description: string;
  readonly contractVersion: string;
  readonly maxInstances?: number | null;
  readonly triggers: readonly PluginTrigger[];
  readonly declares: Partial<Declarations>;
  readonly fields: readonly string[];
}

export const newPackages: Readonly<Record<string, NewPackage>> = {
  "oai-pmh-harvester": {
    name: "OaiPmhHarvester",
    kind: "Harvester",
    description: "Harvests an OAI-PMH endpoint for records in a set, and proposes what is new.",
    contractVersion: "1.0",
    triggers: ["OnSchedule", "OnDemand"],
    declares: {
      identifierTypes: ["Catalog ID"],
      agent: { name: "OAI-PMH harvester", entryPoint: "proposals" },
    },
    fields: ["endpoint", "set", "since"],
  },
  "kramerius7-registry": {
    name: "Kramerius7Registry",
    kind: "Registry",
    description: "Asks a Kramerius 7 instance whether a record is published, through its new API.",
    contractVersion: "2.0",
    triggers: ["OnProposal", "OnIngest", "OnSchedule"],
    declares: {
      rawStates: [
        { raw: "published", state: "Published", isExistingCopy: true },
        { raw: "(absent)", state: "NotFound", isExistingCopy: false },
      ],
    },
    fields: ["base_url", "link"],
  },
};

export { fields as configFieldsOf, noDeclarations };
