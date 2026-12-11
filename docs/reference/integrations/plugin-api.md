# Plugin API

> Decided in [DEC-0019](../../decisions/DEC-0019-plugin-api-and-capabilities.md) (2026-10-30
> and 2026-10-31). Built in the mock, the backend and the client ([L73](../../ledger.md#built-2026-11-18)).

What VERA asks of each plugin kind ([PLG-kinds](plugins.md#plg-kinds)), and how a plugin says
which of it it can do. This is the plugin contract 1.0
([PLG-contract](plugins.md#plg-contract)): the mock's fakes implement it in TypeScript, and the
backend's `plugin-api` module in Java ([B6](../../develop/backend.md#b6-plugins-a-plugin-api-and-one-class-loader-per-version)).
Both are written from this page and from the types in `domain/src/plugin-api/`.
For a step-by-step Java walkthrough, see [Writing a plugin](../../develop/writing-a-plugin.md).

#### PLG-api-call

Every call gets the instance's **context**: its configuration, its secrets, an HTTP client, a
logger and the clock ([B6](../../develop/backend.md#b6-plugins-a-plugin-api-and-one-class-loader-per-version)).
`LocalAccounts` can check a password through `localPasswords()`, scoped to its own instance; the
check is read-only and does not expose the stored hash.
A plugin reaches the outside world only through that client, so its calls are timed out, traced
and recorded the same way. A call never writes to VERA's database and never calls another plugin:
VERA gives it what it needs and writes what it answers. The one thing it reads on its own is its
instance's mirror ([PLG-api-mirror](#plg-api-mirror)), through the context, read-only.

#### PLG-api-session

Catalogs and registries limit how many sessions a client opens in a window, often five minutes.
So each instance talks to the outside world as **one session**: its own cookies, and its own
connections kept open and reused, whichever call or run is speaking.
- **Pace:** an instance has a request limit, at most so many requests in so many minutes, set on
  Plugins; with none set it is 300 requests in 5 minutes. A call over the limit waits for room
  instead of failing, and the wait does not count against its timeout, so a long run such as a
  mirror's first fetch paces itself.
- **Back off:** an answer of 429 or 503 makes the instance wait, as long as its `Retry-After`
  says when it says so, else a second, then two, then four, and the request is sent again.
  A third refusal in a row, or a wait of more than a minute, ends the call as *unavailable*
  ([PLG-api-outcome](#plg-api-outcome)); the instance still waits before its next request, and a
  run resumes from its cursor ([PLG-api-cursor](#plg-api-cursor)).
- **Timeout:** the instance's `timeout`, when its configuration has one, is the timeout of its
  calls.

This is VERA's, not each plugin's: every kind that calls out gets it.

#### PLG-api-outcome

A call ends in one of three outcomes:
- **answered**, with the kind's answer;
- **unavailable**: the outside system did not answer, or the timeout passed. VERA tries again
  later, by the kind's rule; nothing is written;
- **refused**: the outside system answered, and the answer is that this cannot be done (no such
  record, a malformed link). It is not tried again. A refusal carries a code from the kind's
  closed list and the outside system's text, which staff may read and a requester never does.

A plugin that throws, or answers what its types do not allow, is *unavailable* and logged as a
plugin fault.

#### PLG-api-capabilities

A kind has **required operations**, which every implementation has, and **optional ones**,
which a version declares among its declarations ([PLG-declares](plugins.md#plg-declares)) as
`operations`. VERA reads them from the version's declarations file, without running its code,
so Plugins, upload and the dialogs know what a version can do before it is loaded.

When a version is loaded, the declared operations must be exactly the optional interfaces its
class implements; a version where they differ is refused at upload and never runs.

An **instance may narrow** what its version declares, never widen it: an administrator can
switch search off for one catalog, not on for a catalog that cannot search. What VERA offers is
what the version declares and the instance keeps, among enabled instances
([PERM-absent-not-disabled](../access/permissions.md#perm-absent-not-disabled)).

*Why:* the propose dialog's ways in already depend on what a plugin can do ("a Catalog adapter
that searches", "an Input plugin that reads barcodes",
[ACT-ways-in](../access/acts.md#act-ways-in)). Without a declaration, VERA would have to call a
plugin to find out, or trust an instance setting the code may not honour.

#### PLG-api-kinds

Each kind's operations. *Optional* operations are declared in `operations`; the others are
required. Inputs and answers are named here; their fields are in `domain/src/plugin-api/`.

| Kind | Operation | Takes | Answers | Refusals |
|---|---|---|---|---|
| Identity | `begin` | the fixed absolute callback URL and this login's state | a redirect and up to 4 KiB of per-login flow data, or nothing for a form entry | — |
| | `complete` | every callback query parameter, the flow data, fixed callback URL and user id claim; or the form's username, password and user id claim | the external id, email and whether the provider verified it, name, and claims as strings | `wrong_credentials`, `suspended`, `not_allowed` |
| Input | `readBarcode` *(optional)* | a photo | the code read, or none | `unreadable` |
| | `readPhoto` *(optional)* | a photo | what was seen, the values read with confidence, candidate records with why | `unreadable` |
| | `entry` *(optional; EntryLink)* | an incoming `/ask` request: its parameters and the portal's page, which may be null | `{ item: catalogId | identifier | null, unit, reason, origin }`, each nullable; null `item` means VERA reads its own parameters | `origin_not_allowed`, `unreadable` |
| Identifier | `recognise` | a value | whether it is this type, and its normal form | `checksum` |
| Harvester | `harvest` | its cursor ([PLG-api-cursor](#plg-api-cursor)) | new catalog IDs or typed identifiers to propose, and the next cursor | — |
| Catalog adapter | `read` | a catalog id | the record: fields, units, issuance type, the reading's date | `not_found` |
| | `readLink` *(optional)* | a record link or id as pasted | the catalog id | `not_this_catalog`, `malformed` |
| | `search` *(optional)* | a text query | hits: catalog id, title, units | — |
| | `changes` *(optional)* | its cursor | catalog ids changed since, ids replaced by another (old, new), and the next cursor | — |
| | `sync` *(optional)* | its cursor | a page of records to keep, ids to drop and ids replaced by another (old, new), the next cursor, and whether more follow | — |
| | `reparse` *(optional; MirrorReparser)* | a catalog id, stored source and its format | the same kept record as `sync`, extracted offline | — |
| Property source | `values` | the record and its iteration | values for the properties it declares, each with its tier | — |
| Validation | `prepare` *(optional)* | the records in one run chunk | nothing; prepares shared outside-service state before checks | — |
| Registry | `lookup` | the record's identifiers | the raw state and its link, per record found | — |
| Validation | `check` | the record and its properties | defects: rule, field, public and internal text per language, optional link | — |

A validation defect may include an optional absolute `link` for the system where staff can inspect
or repair the finding. VERA stores it with the defect and returns it in the Validations API; an
absent link remains `null` and requires no change from existing plugins.
| Restriction | `check` | the record and its properties | a finding per rule: forbidden or not, until when, why for staff, and optionally what askers read, per language ([STAT-public](../model/status.md#stat-public)) | — |
| Custody | `place` | the request and its document, and the request custody picked for this instance (nullable); the request includes `projectName` | the request custodies that take it | — |
| Classifier | `suggest` | the request (including `projectName`) and its document | a category and why, or none | — |
| List generator | `generate` | the shaping intention, its leaves and shares in scope, the pool, the current members, the pages, the top categories, a correcting allocation | the picks and why each, how many were spread, and each short leaf with its cause | — |
| Link | `canonical` | a pasted PID or viewer address | the canonical link and where it is | `not_this_registry`, `malformed` |
| Publication detector | `detect` | digitized, unpublished iterations with their registry lookup input (document and identifiers) | links found | — |
| Message | `handOff` | recipients, subject, text, and the sender (optional) | an address to open (mailto, a chat link), or *sent* | — |
| Delivery channel | `send` | the recipient, the payload or text | sent | `recipient_rejected` |
| | `test` | the recipient | sent, with the time it took | `recipient_rejected` |

#### PLG-api-export-fields

Export profiles receive these built-in fields as columns. Staff-only fields are blank for people
without staff audience; properties add their own visibility and language labels.

| Field | Audience | Value |
|---|---|---|
| `document.title` | public | Document title. |
| `document.catalogId` | public | Catalog record id. |
| `document.unit` | staff | Volume or issue value from the document's unit. |
| `document.barcode` | staff | Barcode unit value, or the unique mirrored barcode matched to the unit. |
| `iteration.shelfMark` | staff | Shelf mark. |
| `iteration.pages` | staff | Page count. |
| `iteration.category` | staff | Category id. |
| `iteration.priority` | staff | Priority. |
| `iteration.project` | staff | Project id. |
| `iteration.status` | staff | Iteration progress. |
| `list.number` | staff | Digitization list number. |
| `request.number` | public | Request number. |
| `request.askerCount` | staff | Number of people asking. |

An Input instance's ways in are the operations its version declares; it has no `inputMode`. One
Input may read barcodes and photos both, and the propose dialog lays out what the enabled
instances offer.

**Detecting a pasted line's type is not an Input operation.** VERA asks every enabled Identifier
instance's `recognise`: a line one instance recognises gets its type, a line several recognise
asks the person which, and a line none recognises lands as unread. *Paste list* detects types
whenever an Identifier instance is enabled.

**A catalog adapter without `readLink`** takes only its catalog's own ids in *Record link*: VERA
passes what was pasted to `read` as it is, and a link lands as unread. With `readLink`, a pasted
link or id is taken apart first.

#### PLG-api-entry

An outside portal's link reaches VERA at `/ask` ([ACT-entry-link](../access/acts.md#act-entry-link)).
When the link names a `source`, that `EntryLink` instance reads it first: `entry` takes the link's
parameters and the portal's page it came from, and answers the item to land (a catalog id or an
identifier with its type), unit, reason and return origin. Each field may be null; null `item`
means VERA reads its own parameters. So each portal links the way
it can: with VERA's own parameters, or with its own (a record id under another name, its page
address), which its instance takes apart. VERA then checks the item as any other and never
redirects to an origin outside the instance's configured list. Without a `source`, or when the
instance answers nothing, VERA reads its own parameters itself. Which portal hosts a link does not
change the mechanism: each is one more instance.

#### PLG-api-cursor

A call that goes on where the last one stopped (`harvest`, `changes`, `sync`) takes a **cursor**
and answers the next one. VERA keeps the cursor per instance and operation, and stores the next
one in the same transaction as what the call answered, so a run that fails leaves the cursor
where it was and the next run reads the same again. The cursor is the plugin's own text; VERA
never reads it. *Reset* on the instance's drawer clears it, so the next run starts from the
beginning.

#### PLG-api-record-change

A catalog's changes reach VERA on the instance's **schedules**, which an administrator sets
([ENT-schedule](../model/entities.md#ent-schedule)): each scheduled run calls `sync` when the
version declares it, else `changes`. Every changed id that names a document VERA holds runs
that document's *on record change* triggers (the checks, the property sources), as *Recheck*
does. A replaced id relinks its document ([DOC-relink](../model/documents.md#doc-relink)); a
dropped one marks it *No longer in the catalog*. A catalog adapter that declares neither has no
record-change runs; its records are read again only on *Recheck* and at ingest.

#### PLG-api-mirror

A catalog adapter that declares `sync` keeps a **mirror**: VERA stores the records it hands over,
per instance, and keeps them as `sync` says (a page of records to keep, ids to drop). The first
scheduled run fetches the whole catalog page by page; later runs fetch what changed. VERA stores
each page in its own transaction with the cursor ([PLG-api-cursor](#plg-api-cursor)), so a long
first fetch resumes where it stopped.

A mirrored record holds its catalog id, title, units, identifiers, the text to search and the
record itself as the plugin gave it, with the moment it was fetched.
When supplied, its source record and format are kept too. A version declaring `reparse` offers
*Re-read the mirror* on Plugins: VERA reparses sourced rows in batches, updates the mirror and
rechecks documents that name them without calling the catalog or changing its cursor. Rows
without a source are skipped and counted; the next sync fetches them.
Each successful live `read` by an instance that declares `sync` also refreshes that record in the
mirror from the answer VERA already received. This does not make another catalog request or move
the sync cursor. A read answered from the mirror does not refresh it.
- **Search:** VERA searches the mirror itself, by text and by identifier, after at least three trimmed characters. It returns at most 50 results across searched catalogs, with an exact catalog ID first, so an instance with a
  mirror offers Catalog search ([ACT-ways-in](../access/acts.md#act-ways-in)) even when its
  version does not declare `search` and its catalog cannot be searched.
- **Read:** the plugin reads its own mirror through the context, so `read` may answer from it
  without calling the catalog; the reading's date is then the moment the record was fetched.
- **Freshness:** the instance's drawer says when the mirror was last synced and how many records
  it holds.
- **Kept for documents:** a record that `sync` drops while a document VERA holds names it stays in
  the mirror, as last fetched, so the document still shows what it was; the document shows *No
  longer in the catalog* ([DOC-relink](../model/documents.md#doc-relink)).
- **Held records checked:** a catalog may not report every deletion. A `sync` run also reads
  again, one by one, the records VERA's documents name, so a deletion the catalog left out still
  reaches those documents.

Deleting the instance drops its mirror; *Reset* clears the cursor and rebuilds the mirror on the
next run.

Every plugin supplied text is a map from language code to text, with English required. This
includes descriptor rule labels and configuration field labels and help (help includes an
example), validation defect text, restriction reasons, classifier suggestions, list picks and
photo readings. VERA shows the viewer's language, else English, else the first available.

#### PLG-config-check

VERA checks an instance's configuration against its descriptor: required fields present, typed
fields of their type. A `choice` carries localized `{value, label}` options; an `exportField`
reference names a built-in or property export field. A `jq` field names its input (currently
`custody`), whose available paths are returned by `GET /api/plugins/inputs/custody`. The editor
lists those paths and inserts one at the cursor. *Try* sends a document id and draft configuration
to `POST /api/plugins/instances/try`; it evaluates the expression without saving or placing the
request and returns `match`, `no_match` or `error`. Table columns can suggest `documentType` values;
these are hints and do not restrict saved values. What a value means is the implementation's: an implementation that reads
something out of its configuration (an expression, a table, an address) may check it when an
instance is created or saved. It gets the values as saved, secrets left out, and answers the
fields it cannot work with, each with a text in the language map. Saving is then refused 422
`plugin.config_invalid`, each field an error pointing at `/configuration/<key>`, and the editor
shows its text beside that field. The check works offline: whether an address answers shows at
the first call. A check that fails is logged as the plugin's fault and does not stop the save.
The shipped JqCustody, ShelfMarkToSize, Aleph OAI and Kramerius plugins check theirs.

#### PLG-api-version

The contract described on this page is version 1.0. Its optional capabilities are part of this
version; the descriptor's `contractVersion` names the version a plugin needs. VERA accepts a
plugin built for the same major version when its required minor version is no newer than VERA's,
and refuses a plugin that needs a newer minor or another major.
