# VERA in a digitization line

This document describes the role VERA 1.0.0 plays in a library's digitization line and how a line
connects to it. It is for those who design and run a line, and for those who assess VERA as a
research and development result. Operating details are in the [user guide](user-guide.md) and the [administrator guide](admin-guide.md).

## What VERA does in the line

VERA is the **planning and record layer** before scanning and after it. It decides **what** is
digitized and **when**, and keeps a record of every document until it is published.

```
 Catalogs (Aleph, SKC) Registries (Kramerius, RDCZ)
       │                       │
       ▼                       ▼
 ┌──────────────────────────────────────────────┐
 │ VERA                                         │
 │  proposals → decisions → record checks       │
 │  → categories and intentions → a list        │
 └──────────────────────────────────────────────┘
       │ the list (export, hook)        ▲ done, link
       ▼                                │
 ┌──────────────────────────────────────────────┐
 │ Digitization line                            │
 │  fetch from the stacks → scan → process      │
 │  → store and make available (Kramerius)      │
 └──────────────────────────────────────────────┘
```

| VERA does | VERA does not |
|---|---|
| take proposals from readers, staff and projects | scan or drive scanners |
| check the catalog record (Aleph, SKC) and existing copies (Kramerius, RDCZ) | repair the catalog: it reports a defect and links to the catalog |
| watch the rules that forbid digitization | make images, OCR or preservation packages |
| plan the work by categories, intentions, projects and page targets | store scans |
| build **digitization lists** for the scanning room | |
| record progress and publication, and tell the askers | |

So VERA does not depend on how the line scans or where it stores. The line may be NDK, the
library's own line or an outside supplier; for VERA it is always **who receives the list** and
**how the result comes back**.

## What the line receives from VERA

The unit of work is the **digitization list**: a number (such as `L-2026-014`), a name, start and
end dates, and documents. Each document carries its catalog record ID, unit, title, type, shelf
mark, identifiers (NBN, ISBN, ISSN), page count, properties (size or binding, say), category,
priority and project.

A list reaches the line in one of these ways:

| Way | How | Suits |
|---|---|---|
| **Export by hand** | a digitization curator chooses *Export…* on the list and passes the file on | small volume, a transition |
| **A hook with an attachment** | on a list event (`list.started`, `list.created`) VERA sends a message with the export attached | regular operation without a person |
| **A hook with data** | VERA sends a JSON document with the list and all its documents | a line that processes the data by machine |

**Export profiles** decide what the file holds. Shipped are *For scanning* (CSV: shelf mark, barcode,
title, volume, pages, sorted by shelf mark so the documents can be fetched from the stacks in order) and
*Overview* (XLSX). An administrator sets up another in the application: the columns are picked from
a list of fields, with no programming.

**Hooks** send a message to a fixed place when something happens. For a line these matter:

| Event | When |
|---|---|
| `list.created` | a list is made |
| `list.started` | a list starts (on its start date or with *Start now…*); the scanning room should begin |
| `list.dates_moved` | its dates change |
| `iteration.listed` | a document joins a list |
| `iteration.not_digitizable` | a document could not be digitized |
| `list.marked_done`, `iteration.digitized` | the list is done, its documents digitized |
| `iteration.published` | a document has a link and is published |
| `list.deleted` | a list is cancelled |

Every message carries a JSON document with schema `vera.hook/1`: the event, who or what caused it,
what changed and, for a list event, **the whole list with every document**, so the receiver need
not call VERA back. Events have stable IDs, so a receiver recognizes a repeated delivery. Within a
schema version fields are only added, never changed or removed. It is described in the repository,
[the hook description in the repository](https://github.com/moravianlibrary/vera/blob/main/docs/reference/integrations/hooks.md).

**Delivery channels** decide how a message leaves. VERA 1.0.0 ships email (*SmtpMailer*), which
can attach the export. A channel is a plugin, so **a webhook (HTTPS), SFTP, a shared folder or
chat** is added as its own plugin on the plugin API, without changing VERA. For each delivery VERA
records the attempts, retries failures as the hook says and shows what did not get through.

## What comes back from the line to VERA

| Step | Today (1.0.0) | Can be added by a plugin |
|---|---|---|
| a document could not be scanned | a curator chooses *Could not be digitized…* on it, with a reason for the askers | |
| a list is scanned | a curator chooses *Mark Done…*; its documents are *Digitized* | |
| a document is published | a curator enters its link (*Add link…*, an address or PID); askers see *Available* | the shipped *KrameriusPublicationDetector* can find the link in Kramerius on a schedule |
| a copy already exists elsewhere | a Kramerius or RDCZ registry instance finds it at proposal, ingest and recheck | more registries |

A curator can confirm publication, or an instance of the shipped *KrameriusPublicationDetector*
can find the link on a schedule. Configure it with the API and viewer address for the Kramerius
instance.

## What a new line needs

1. **Agree on what the line needs to know**, and set the export profile (columns and sort) to
   match. No programming.
2. **Choose the hand-over**: email with an attachment works now (a hook on `list.started` with an
   export profile); for a machine hand-over write a **delivery channel** (webhook or SFTP). It is
   a small plugin on a stable interface (plugin contract 1.0, a signed `.jar` package).
3. **Close the feedback**: until the line reports by itself, a curator marks the list done and adds
   the links; with a **publication detector** the links come in by themselves.
4. **Plan to the line's capacity**: the digitization curator sets the size and length of the lists
   (pages, dates); intentions and category mixes keep the line working on what the library set out
   to do.

## Technical summary

- VERA is a web application (Java 25, Spring Boot, PostgreSQL 18; a React client) deployed with
  Helm, Docker Compose or straight onto a server; its source is open (GPL-3.0) at
  <https://github.com/moravianlibrary/vera>.
- Everything VERA needs from outside is a **plugin** on a versioned, signed interface: the catalog,
  registries, record checks, logins, delivery channels, exports. A new line, another catalog or
  another repository connects through a plugin, not by changing the application.
- Every change and every event goes to the audit trail; operation is observable (OpenTelemetry,
  ClickHouse, HyperDX).

The software VERA was funded by the Institutional support for long term conceptual development of a
research organization (The Moravian Library) by the Czech Ministry of Culture.
