# Changelog

All notable changes to this project are documented here.

## [Unreleased]

## [1.0.0] - 2026-12-14

The first release of the rewritten VERA. It replaces the earlier system (0.x, now on the `legacy`
branch) with a new backend, a new client and a versioned plugin API; 0.x data is moved over by a
one-time migration.

### Added

**For readers and staff**
- Propose documents one by one or as a batch: typed, pasted, from a file, from a catalog search or
  by barcode. Each item is checked against the catalog at once; an identifier entered as the wrong
  type switches to the type entered again.
- My Documents: follow your own requests until the document is published in Kramerius.
- Documents: one searchable list of everything VERA knows, with filters, saved tabs and a detail
  that says in words what holds a document up.
- Watchlists: save any filter and be told by email or browser notification when something new
  matches; every message links to switching notifications off without logging in.

**For curators**
- Requests: decide one proposal or a whole batch, with a suggested category where a classifier is
  set up; custody rules decide who sees which proposals.
- Validations: catalog record checks (MARC rules, MarcComparator), restrictions (a jq restriction;
  MZK forbids holdings marked *nelze digi*) and registries (Kramerius, the Czech digitization
  registry RDCZ), grouped by category or defect. VERA links to the catalog and rechecks; it never
  edits records itself.
- Recheck many documents at once, as a run that reads the catalog mirror where it can; a run's items
  and errors can be downloaded as CSV.

**For digitization planning**
- Categories, intentions (what to digitize, with funding and targets) and mixes (proportions
  between categories).
- Digitization lists: built by hand, generated from an intention or from Documents, numbered and
  followed until done; exported for scanning (CSV, XLSX) or handed to a digitization line by a hook
  when they start.
- Projects with their own documents, members, pace and decisions.

**For administrators**
- User management: roles with grants and scopes, groups, request and category custody; six roles
  ship with VERA, described in Czech and English.
- Logins: local accounts and any OpenID Connect provider, with group-to-role mappings.
- Plugins: catalog adapters (Aleph over OAI-PMH, with a searchable mirror that keeps the source
  records), registries, validations, restrictions, Kramerius links and a publication detector,
  mail, exports and more, each a signed package on a versioned plugin API.
- Hooks, tasks and schedules; a system announcement above every page and on the login page; an
  audit trail of who changed what, viewable in HyperDX.
- A new installation comes with system watchlists for each role, predefined properties (page
  count, material type, shelf mark, title) and an overall intention.

**Everywhere**
- Czech and English throughout, including the texts VERA ships; works on a phone.
- A user guide in Czech and English (`docs/guide`, published on GitHub Pages), and
  INSTALLATION.md for Helm, Docker Compose and bare metal.
