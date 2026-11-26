# DEC-0024: Every entity is identified by a UUIDv7; people read numbers, code reads keys

> **Decided** on 2026-11-26.

**Context.** VERA's ids grew one kind at a time, all stored as `text`:
- **short counters** (`u1`, `g3`, `pc1`, `c22`, `p4`, `i6`, `t1`, `d2`, `pt1`, `pi24`, `up1`,
  `s1`, `T-17`, `B-0001`, `L-2026-015`), each the highest existing number plus one, read from
  the whole table;
- **prefixed random UUIDs** (`D-…`, `R-…`, `IT-…`, `E-…`, `H-…`, `HD-…`, `HX-…`, `WM-…`,
  `WP-…`);
- **plain random UUIDs** (watchlists, push devices, publication links).

This has three faults:
- **Counters collide.** Two people creating a category at once, or two API replicas, compute the
  same `c23`; one fails on the primary key.
- **Counters are reused.** When the highest-numbered item is deleted, the next one takes its
  number and inherits what pointed at the old one: its events, watchlist filters, links in mail.
  Only mixes guard against it (`deleted_mix_ids`).
- **Text keys are large and slow.** `D-<uuid>` as text takes about 39 bytes against a `uuid`'s 16,
  in the primary key and in every foreign key that points at it, and is compared under the
  database's collation rather than byte by byte. Random UUIDs also scatter inserts across the
  index. Documents, requests, iterations, events and the catalog mirror are the tables where this
  shows.

Configuration referred to other configuration by typed ids (`periodical→c22` in Material type),
which is what kept the counters short.

**Decision.**

*The rule.* Every entity's id is a native PostgreSQL **`uuid`**, generated as **UUIDv7**:
- **Stored as `uuid`** in the primary key and in every foreign key.
- **Version 7**: the first 48 bits are the creation time in milliseconds, so new rows land at the
  end of the index, as with an auto-increment, and ids sort by creation.
- **No prefix**, in the database or in the API. The type is known from where the id appears: the
  URL (`/documents/{id}`), the contract's field (`documentId`), or an event's `subject_type`
  beside its `subject_id`.
- **Made by the application**: one `Ids.next()` in the backend and one in the contract for the
  mock, both from the injected clock, monotonic within a millisecond. An act knows its new rows'
  ids before it inserts them, and tests with a fixed clock get the same ids each run. PostgreSQL's
  `uuidv7()` is the column default, for rows SQL inserts directly.
- **Typed in the contract** as `z.uuid()`.
- **Never reused**: a deleted id is gone.
- **Never typed by a person.** Wherever configuration refers to another record, the client offers
  a picker that shows the name and stores the id: Material type's category table first.

*Exception 1: keys.* What the code, the seeds, plugin descriptors or other configuration name by
hand keeps a short, immutable key instead of a uuid:

| Entity | Key |
|---|---|
| roles | a slug: `reader`, `curator`, `dig-curator`, …; a new role's slug is made from its first name and never changes when it is renamed |
| property definitions | `size`, `pages`, … (as now) |
| plugin implementations | the descriptor id, `cz.mzk.vera.kramerius-registry`, replacing `pt1` |
| plugin packages | implementation and version (as now) |
| permissions, event codes, refusal codes | as now |

Records a seed ships, such as the *Local accounts* and *Mail server* instances and the *Fallback*
request custody, take **fixed uuids written in the seed**, so scripts and extending seeds can name
them.

*Exception 2: numbers.* Where people say or write a number, the record carries a separate
`number`, unique and never reused, beside its uuid. It is shown in the client, in mail and in hook
payloads, and search finds a record by it; links carry the uuid.

| Entity | Number | Made by |
|---|---|---|
| digitization lists | `L-2026-015` | a counter row per year, taken with `UPDATE … RETURNING`: restarts each year, no gaps |
| batches | `B-0001` | a sequence |
| task runs | `T-17` | a sequence |
| requests | `1234`, for *your request 1234* in mail and on the phone | a sequence |

A sequence never repeats a number and may skip one when a transaction rolls back. Documents take
no number: people find them by catalog id, barcode or title.

*Exception 3: what other systems own.* Catalog record ids, registry ids and identity external ids
are other systems' keys and stay `text` beside VERA's uuids. Tokens stay keyed by their SHA-256
hash, and a login flow by its random handle. Child rows stay keyed by their parent's id and a
position. The one-row tables (`task_retention`, `test_clock`) keep their fixed keys.

*Table by table.*

| Tables | Primary key now | After |
|---|---|---|
| `documents`, `requests`, `iterations`, `events` | `D-`, `R-`, `IT-`, `E-` + UUIDv4 | `uuid` v7; `requests.number` |
| `hooks`, `hook_deliveries`, `hook_attempts` | `H-`, `HD-`, `HX-` + UUIDv4 | `uuid` v7 |
| `hook_events` | the event's id | the event's `uuid` |
| `watchlists`, `push_devices` | UUIDv4 | `uuid` v7 |
| `watchlist_mail_windows`, `watchlist_push_batches` | `WM-`, `WP-` + UUIDv4 | `uuid` v7 |
| `watchlist_baselines` | `user:watchlist:version` in one string | a key of the three columns |
| `users`, `groups`, `request_custodies`, `categories`, `projects`, `intentions`, `intention_templates`, `mixes` | counters | `uuid` v7; `deleted_mix_ids` goes |
| `plugin_instances`, `plugin_uploads`, `schedules` | counters | `uuid` v7 |
| `plugin_implementations` | `pt<n>` | the descriptor id |
| `roles` | the name, or `name-2` | the slug |
| `digitization_lists` | `L-<year>-<000>` | `uuid` v7; `number` from the year's counter |
| `batches` | `B-<0000>` | `uuid` v7; `number` from a sequence |
| `runs` | `T-<n>` | `uuid` v7; `number` from a sequence |
| publication links (in an iteration) | UUIDv4 | `uuid` v7 |
| correlation ids (in events) | UUIDv4 | `uuid` v7 |
| `jobs`, `outbox`, `audit_outbox` | `bigint` sequences | as now: internal queues that nothing outside refers to |

Every foreign key and every id held in `jsonb` (event subjects and changes, mix shares, intention
scopes, watchlist filters, plugin settings) follows its target.

**Rejected.**
- *A `bigint` key inside and a uuid outside*: the fastest joins, but two ids on every row, a
  lookup on every API call, and both in every seed and test. At VERA's size, hundreds of
  thousands of documents and requests and a few million catalog records, a 16-byte UUIDv7 key is
  fast enough.
- *Integers everywhere*: no type, guessable, they tell how many records exist, and the database
  must hand out each one.
- *Random UUIDv4*: inserts scatter across the index, which slows as the table grows.
- *Prefixed text ids*: larger and slower to compare, for a type the context already gives.
- *Counters kept short by sequences*: fixes the collisions and the reuse, but keeps text keys and
  ids that configuration types by hand; pickers remove the reason for short ids.
- *Shorter ids in URLs* (a uuid in base62, 22 characters): a display form that changes nothing
  underneath; left for later.

A UUIDv7 tells when its record was created, to the millisecond. VERA shows those dates anyway.

**Order of work.**
1. `Ids.next()` in the backend and the contract, with tests for order and monotonicity.
2. The contract: ids as `z.uuid()`, numbers as their own fields, role slugs, descriptor ids for
   implementations; the OpenAPI and seed schemas regenerated.
3. The seeds and the mock's fixtures with uuids, fixed uuids for shipped records.
4. The migrations: `uuid` columns and foreign keys, the number columns, their sequences and the
   year counter. No database in use holds data worth converting yet, so the migrations change the
   schema, and seeds and installations start again.
5. The backend: `Ids.next()` replaces `RecordIds`, `UserIds`, the `UUID.randomUUID()` ids and the
   parsing of ids (`s<n>`, `B-`, `L-<year>-`).
6. The client: pickers where configuration names a record; numbers shown where ids were.
7. The recordings made again, and the journeys run.
8. The reference: hook payloads carry the uuid and the number
   ([hooks](../reference/integrations/hooks.md)), and the examples that show ids.
