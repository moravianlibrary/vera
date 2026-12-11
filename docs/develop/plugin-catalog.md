# Plugin catalog

The implementations VERA ships for production, by kind, in the order of
[PLG-kinds](../reference/integrations/plugins.md#plg-kinds). Agreed on 2026-10-29. The engine
builds a fake of each one it needs ([engine.md](engine.md)); the real ones come with the backend.

## Identity

| Implementation | Instances | Notes |
|---|---|---|
| `LocalAccounts` | Local accounts | form login; staff without a library account, and, with `signup` on, anyone who creates their own ([DEC-0016](../decisions/DEC-0016-local-sign-up.md)); `mail_channel` names the mailer for its emails |
| `OidcIdentity` | MZK Keycloak | OpenID Connect authorization code login with PKCE; an administrator configures the issuer, client and secret, then maps provider groups through identity claims. |

*Match by email* only for an instance whose email claim is verified.

### `LocalAccounts`

The form entry answers no redirect. `complete` accepts only a username and password form and
checks it through VERA's instance-scoped `localPasswords()` context; a match answers the username
as the external id and name, while a missing account or wrong password is refused as
`wrong_credentials` ([PLG-api-call](../reference/integrations/plugin-api.md#plg-api-call),
[PLG-api-outcome](../reference/integrations/plugin-api.md#plg-api-outcome)). It makes no HTTP
fallback call. VERA refuses a matched account that is suspended ([ACCESS-suspend](../reference/access/people.md#access-suspend)).

Its configuration retains the seeded keys: `signup` is `on` or `off`; `password_min` is a
positive decimal character count; and `mail_channel` is an enabled Delivery channel instance id.
VERA uses these for sign-up, password length and email delivery ([ACCESS-sign-up](../reference/access/people.md#access-sign-up));
the plugin does not perform those operations.

### `OidcIdentity`

The redirect entry discovers the provider from `issuer`, sends the configured `scopes` (default
`openid email profile`) with a fresh PKCE challenge and nonce, and exchanges the returned code
through VERA's plugin HTTP client. It validates the ID token's signature, issuer, client audience,
expiry and nonce. `client_secret` is secret configuration; `groups_claim` defaults to `groups`.
String groups become `group <name>` claims, with a leading slash removed for Keycloak group paths.

## Input

| Implementation | Notes |
|---|---|
| `BarcodeReader` | camera or photo barcodes; must keep up with a hardware scanner's ≈ 4 s cadence ([prod-profile.md](prod-profile.md)) |
| `CoverRecognition` | covers in stacks, several books and several stacks per photo |
| `ShelfMarkRecognition` | shelf marks on spines |
| `CatalogCardRecognition` | catalog cards |
| `EntryLink` | one instance per outside portal that links into VERA ([ACT-entry-link](../reference/access/acts.md#act-entry-link)); first instance: Tlačítko digitalizovat |

The recognition inputs return, per item recognised: the catalog record and unit when found, the
identifiers matched with their types, and the evidence, a crop of the photo per item.

### `EntryLink`

`allowed_origins` is a whitespace-separated list of origins VERA checks before offering a return
link; the plugin does not enforce it ([ACT-entry-link](../reference/access/acts.md#act-entry-link),
[PLG-api-entry](../reference/integrations/plugin-api.md#plg-api-entry)). `record_parameter` is an
optional query parameter name for a portal's catalog record id; when absent or empty, no portal
specific record parameter is read. The plugin also reads VERA's `record`, `identifier`, `type`,
`unit` and `reason` parameters; reason is limited to 500 characters. It answers the page's origin
for VERA to check. The plugin returns no refusals; VERA handles the `origin_not_allowed` check, and
an unparseable page has no origin ([PLG-api-kinds](../reference/integrations/plugin-api.md#plg-api-kinds)).

## Identifier

`Pattern`: one instance per identifier type (MZK sysno, barcode, shelf mark, ČNB). ISBN and ISSN
need a checksum, which a pattern cannot check: a `Pattern` option for the check digit, or an
`IsbnIssn` implementation.

## Harvester

| Implementation | Finds |
|---|---|
| `DnntoFromCatalog` | MZK records that could get the DNNTO licence if digitized |
| `DnntoFromSdnnt` | documents with DNNTO in SDNNT that no library has digitized |
| `PeriodicalGaps` | missing volumes of periodicals partly digitized in Kramerius (*Kontinuita*, 2 101 documents in the old VERA) |
| `SftpFile` | new files in an SFTP directory (CSV or TXT, the propose dialog's columns); each file one batch, then moved aside |
| `GoogleSheet` | new rows of a Google Sheet, through a service account; remembers the last row read |

A harvester proposes as its agent. A file or a sheet filled by other people is the harvester's
ask, not theirs: someone who should be the requester and be told the outcome comes in through
an entry link instead.

## Catalog adapter

| Implementation | Notes |
|---|---|
| `AlephOaiCatalogAdapter` | MZK Aleph through OAI-PMH; reads records and change headers, and resolves VuFind/Aleph links. No search of its own; it keeps a mirror through `sync`, which VERA searches ([PLG-api-mirror](../reference/integrations/plugin-api.md#plg-api-mirror)). It stores each MARCXML record and can re-read the mirror offline after extraction changes. One instance per base; it mirrors its `set`, by default the base's full set, which ends in `-VDK` (`MZK01-VDK`, `MZK03-VDK`). The first pass reads the whole set, later ones what changed since the newest datestamp read. Aleph's OAI pages hold 30 records, its tokens carry their own position, and it reports deletions only *transient*ly. It never says which record replaced a merged one, so a merge shows as a dropped record. |
| `XmlDumpCatalogAdapter` | a downloaded catalog dump, refreshed on schedule; the reading's date is the dump's |

For `AlephOaiCatalogAdapter`, `opac_url` is the catalog home page used by ways-in links. `record_url`
is an optional absolute HTTP(S) template for a record page and must contain `{catalogId}`, `{base}` or
`{number}`; without one of these placeholders the setting is invalid. `marc_url` is an optional
template for the record's full MARC view. `{base}` and `{number}` split the catalog ID at its last
hyphen. The MZK record template is `https://vufind.mzk.cz/Record/{catalogId}`.

For `300 $a`, the page count adds numbered or bracketed `s.`, `p.` and `stran` parts, counts each leaf (`l.`, `list.` or `listů`) as two pages, counts each map as one leaf, and includes page ranges and Roman preliminaries. It ignores volumes without pages, dimensions, and text after `:` or `;`.

## Property source

| Implementation | Notes |
|---|---|
| `MarcExtentPageCount` | page count parsed from 300 $a; the old catalog counts were off by ~22 % |
| `SiblingVolumePageCount` | periodicals: the median of the title's volumes already digitized |
| `PageCountPredictor` | fallback only, low tier: the old one was off by 187 % |
| `ShelfMarkToSize` | size from the shelf mark's prefix |
| `JqProperty` | any property by a jq expression over the record |

### `ShelfMarkToSize`

`table` is an optional comma-separated list of `prefix → size` pairs (also `->`), where the size
is a value of the `size` property. The longest matching prefix wins. `tier` is an optional decimal
integer and defaults to `50`. `values` answers the `size` property at that tier only when a prefix
matches; otherwise it answers nothing. It has no refusal codes, and no MZK prefix table is shipped
([PLG-api-kinds](../reference/integrations/plugin-api.md#plg-api-kinds)).

## Registry

| Implementation | Instances | Notes |
|---|---|---|
| `KrameriusRegistry` | one per Kramerius: MZK, NDK, ČDK | Looks up digital copies in Kramerius. |
| `RdczRegistry` | RDCZ | Looks up Czech digitization registry records by ČNB, ISBN/ISSN, barcode or record id; preserves RDCZ's raw state and links to the record. |

## Validation

| Implementation | Notes |
|---|---|
| `MarcComparator` | a client of the separate MARC comparator application: asks its API to validate a record against SKC and ČNB and maps the answer to defects. The application keeps its own catalog data; VERA keeps none for it. `poor_below` chooses the lowest match-quality band to flag: `Poor` flags Poor only; `Moderate` flags Poor and Moderate. A legacy numeric value behaves as `Poor` until an administrator chooses a band. `client_url` adds a link from each validator defect to the comparator record. `validators` selects which validator names to include, one per row; empty means all. Comparisons are unaffected by this filter. Invalid and ForReview validations become defects; Valid and AdditionalInfo do not. Unknown validators and future statuses remain defects. Most differences in prod: 300, 260, 264, 008, 020, 250, 015 |
| `FieldsCompleteness` | required fields per issuance type; a periodical volume needs its year (235 failures in the old VERA) |

## Restriction

| Implementation | Notes |
|---|---|
| `JqRestriction` | `condition` is a required jq 1.6 filter over `{ document, properties }`; the properties object maps each property key to its value. An exact `true` answers one forbidden finding, with the configured public and internal texts per language and an optional rule code (default `jq`). An invalid expression is rejected when saved. |

MZK's *Nelze digitalizovat (996 $p)* instance reads `holding_note`, supplied by Aleph from 996 $p, and forbids records whose note contains *nelze digi*. It is limited to MZK01 and MZK03.

## Custody

`JqCustody`.

### `JqCustody`

`expr` is a required jq 1.6 filter over `{ request, document, record }`; `request.project` is the
project name, and `record` is null until record data is added to this API. An exact `true` output
places the proposal in the instance's picked request custody; other outputs place it nowhere. A
missing custody choice places nothing. An invalid expression or evaluation error fails the plugin
call and makes no placement ([ACCESS-custody-by-plugins](../reference/access/custody.md#access-custody-by-plugins),
[PLG-api-kinds](../reference/integrations/plugin-api.md#plg-api-kinds),
[PLG-api-outcome](../reference/integrations/plugin-api.md#plg-api-outcome)).

## Classifier

`MaterialType` · `PlaceOfPublication`. Worth trying later: a classifier trained on past
approvals (17 000 labelled documents in the old VERA).

### `MaterialType`

`table` is a comma-separated list of `type → categoryId` pairs; `->` is also accepted, and type
matching ignores case. For example, `periodical→c22, map→c4`. A matching document type answers
that category with why `Document type: <type>`; an unmapped type answers no suggestion. It has no
refusal codes ([PLG-api-kinds](../reference/integrations/plugin-api.md#plg-api-kinds)).

## List generator

`PriorityThenMix`: fills by priority first, then by the intention's mix proportions (the old
VERA's generator, there called *PriorityFirst*) · `ShelfAdvisor`.

### `PriorityThenMix`

`overfill` (optional, 1 by default) weighs pages over a goal against pages short: 1 takes whatever
lands closer, 0 never goes over, 100 fills up; saving refuses a value below 0 or not a number.
`order` must be `priority,asked`; VERA supplies the pool in descending priority, then oldest
request order. A mix is filled leaf by leaf within that order, each as close as
[PLAN-generate-fit](../reference/planning/generation.md#plan-generate-fit) allows. A share whose
category runs out of items spreads to the nearest eligible category and is reported as a shortfall. Without a mix, the
same order fills the requested page total without a category split. A correcting allocation does
not spread. Version 2.0.0 (contract 1.8) replaced the earlier `tolerance` and its 50 pages of slack. These
answers follow [PLAN-generate](../reference/planning/generation.md#plan-generate),
[PLAN-generate-fit](../reference/planning/generation.md#plan-generate-fit),
[PLAN-generate-mix](../reference/planning/generation.md#plan-generate-mix),
[PLAN-generate-correcting](../reference/planning/generation.md#plan-generate-correcting) and
[PLAN-generate-no-mix](../reference/planning/generation.md#plan-generate-no-mix).

## Link

`KrameriusLink`: a PID or viewer address to the canonical `/view/uuid:…` link, naming which
Kramerius. Set `base_url` to the viewer's base address. An iteration may hold several links
([DEC-0014](../decisions/DEC-0014-several-publication-links.md)).

## Publication detector

`KrameriusPublicationDetector`: looks up ČNB and barcode identifiers in Kramerius for each
digitized, unpublished iteration. Configure `api_url`, `client_url`, and optionally `timeout`.

## Message

`MailtoMessage` · `SlackMessage` · `SlackBotMessage` (VERA's Slack app posts a direct message to
the recipients; its result is *sent*).

### `MailtoMessage`

`cc_sender` is `on` or `off`. `handOff` returns a `mailto:` address with the supplied recipient
addresses, subject and text URL-encoded; when enabled, the caller's email is added as the `cc`
address ([PLG-api-kinds](../reference/integrations/plugin-api.md#plg-api-kinds)). The hand-off
does not send or retain a message ([MSG-handoff](../reference/integrations/messaging.md#msg-handoff),
[MSG-keeps-nothing](../reference/integrations/messaging.md#msg-keeps-nothing)).

## Delivery channel

| Implementation | Notes |
|---|---|
| `HttpWebhook` | |
| `SlackNotifier` | |
| `SftpDrop` | |
| `SmtpMailer` | SMTP with optional password login; opens its own connection |
| `GmailAccountMailer` | the Gmail API with an OAuth2 client from Google Cloud Console; send-only scope |
