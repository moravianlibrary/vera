# Changelog

All notable changes to this project are documented here.

## [Unreleased]

## [1.0.0-rc14] - 2026-12-14

### Fixed

- MarcComparator processes only records the comparator holds and has not processed yet, and says
  which record it could not fetch, instead of queuing empty processing.
- Validations' *Defect* filter offers only validations and catalogs, not logins or mail.

## [1.0.0-rc13] - 2026-12-14

### Fixed

- A recheck that finds more defects than before no longer fails with "Invalid event data for
  iteration.rechecked"; its history counts the defects that went, not the difference in counts.

## [1.0.0-rc12] - 2026-12-14

### Added

- A user guide in Czech and English (using VERA, administering it, VERA in a digitization line),
  built with MkDocs for GitHub Pages (`make guide`, `make guide-pages`).
- A NOTICE file; the README leads with what VERA does and links the guide.

### Fixed

- Starting a recheck of many documents takes about a second instead of a minute.
- A cancelled recheck stops before its next document, not after the batch of 200.
- A run whose work fails (a plugin unavailable, say) ends as failed with the reason, instead of
  showing *Running* forever and keeping its schedule from starting again.
- MZK03's catalog mirror schedule says what its first run reads.

## [1.0.0-rc11] - 2026-12-14

### Fixed

- A recheck reads the catalog for a document without property sources, so migrated documents get
  their catalog page count and holding notes.
- Registry states are mapped from the states the registry plugin declares, so RDCZ's Czech states
  are no longer *Unmapped*; RDCZ finds a monograph digitized from another library's copy.
- A registry answer is named by its instance everywhere ("MZK Kramérius").
- `/documents/<id>`, `/requests/<id>`, `/lists/<id>` and `/tasks/<id>` open the item, so links
  already sent in task items, CSVs and hooks work.
- A run's items CSV and its Errors tab list every item and error, not only the drawer's preview;
  the run log names a document by its catalog ID.
- A dialog's explanation shows under its title; the bulk recheck confirmation has its text again.
- The proposal dialog switches an identifier entered as the wrong type to the type entered again,
  and its catalog search shows that it is searching or failed.
- A schedule shows a run started from it with *Run now* as its last run.
- Czech screens show labels instead of codes (document types, defects, identifier types, property
  types and units, watchlist filters); lists say whether filters hide everything; the users count
  reads once; a drawer shows its title once; *Intentions* shows that it is loading; numbers are
  grouped; dialog footers reach the edges.
- An intention's funding and project must agree, and a schedule keeps only its cadence's fields;
  both used to fail with a server error.

### Changed

- Re-reading the mirror and rechecking in bulk are much faster: indexed mirror reads in larger
  batches, the jq restriction compiles each configuration once, and MarcComparator reads a record
  before it fetches or processes it.
- The navigation reads only what is new in watchlists, and watchlist counts are computed in one
  query each, so pages no longer wait seconds for the sidebar.

## [1.0.0-rc10] - 2026-12-11

### Fixed

- Rechecking documents in bulk reaches the server; its confirmation states the count once and the
  started run opens.
- Starting a plugin run or re-reading a mirror opens the run, so its progress shows at once.
- The Plugins page no longer counts a catalog's whole mirror on every load; the mirror line shows
  when it was last synced.
- *Re-read the mirror* is in the instance's menu, long settings wrap in the drawer, and a catalog's
  web address (`opac_url`) shows among its settings.
- The selected item of the collapsed navigation sits centred.

## [1.0.0-rc9] - 2026-12-11

### Added

- An RDCZ registry plugin: VERA checks the Czech digitization registry (Registr digitalizace) by
  ČNB, ISBN/ISSN and barcode, and MZK's installation enables it.
- A jq restriction plugin with a text for askers and one for staff; MZK's Aleph holdings expose
  996 $p notes as the staff-only *Holding note* property, and MZK's installation forbids holdings
  marked *nelze digi*.
- Kramerius PID and viewer links, and a publication detector that adds links to digitized MZK
  documents; MZK's installation includes both, with the nightly schedule paused.
- Documents can be rechecked in bulk, as a cancellable task that reads complete mirror records when
  it can.
- The catalog mirror keeps each record's source (MARCXML for Aleph); *Re-read the mirror* applies a
  changed extraction without fetching the catalog again.
- A run's items can be downloaded as CSV, with catalog IDs, units, titles, outcomes and links.
- Documents can be filtered by the state of their catalog record, and a record gone from the catalog
  or replaced in it is a validation defect.
- A document's catalog ID opens its record in the catalog, with a link to its MARC view beside it;
  catalog adapters take record and MARC address templates.
- MarcComparator defects link to the comparator's record, and administrators choose which of its
  validators count.

### Changed

- A live catalog read (ingest, recheck, relink) refreshes the record's mirror row, source included,
  without moving the sync's cursor; ingest no longer needs the record to be in the mirror.
- Watchlist matching resolves recipients in bulk, once per access group rather than per user.
- A long run's batches are their own traces, linked to the run's.

### Fixed

- A document already in a watchlist is no longer announced as new when it changes.
- MarcComparator's poor-match setting uses the service's quality bands, its rule codes match the
  service, and informational results no longer hold documents in Validations.
- *Record link* reads today's VuFind addresses, and the proposal dialog opens the catalog's home.
- Run items name their document by catalog ID and unit, and link to it.
- Records removed from a catalog without a trace are found by the check of held records, and a
  catalog error no longer marks a document's record as gone.
- Sorting Documents or Requests without grouping no longer fails.
- The API refuses texts, watchlist audiences, property types and list generations carrying keys
  VERA does not know, and a name in no language, instead of storing them; a body it cannot read is
  refused as a bad request, not a server error.
- A start-up that cannot finish completing watchlist baselines no longer keeps VERA from starting.
- A registry badge names the state in the viewer's language; filter counts end at the menu's edge.
- A request names its batch by number, not by its internal ID.
- A recheck's history entry no longer carries an English reason.
- The navigation's scrollbar, the narrow-screen navigation panel and the system announcement page
  look as intended.

## [1.0.0-rc8] - 2026-12-10

### Added

- A guide to writing a plugin, with a webhook delivery channel as its worked example.
- The plugin API is published as `cz.mzk.vera:plugin-api` on GitHub Pages.

### Changed

- Code comments cite reference rules by ID instead of the removed drafting documents.
- The Helm repository is `https://moravianlibrary.github.io/vera/charts`.
- The reference keeps the model's relationships and enumerations; the drafting material is removed.
- English role names are capitalized (*Reader*, *Staff*, …), and the page *Documents Validations* is
  *Validations*.
- `make check` stays quick and offline; the plugin API publish check runs with `make
  release-assets`.

### Fixed
- The Access stream keeps every request again and has its own HyperDX source; traces no longer hold
  idle polls and probes, and a browser trace continues into the backend.
- The deployment wizard turns sign-up on when asked, gives the OpenID Connect button its text in
  both languages, and carries its Observability choice into the chart values.
- The *For scanning* export carries the barcode and the volume, through the new export fields
  `document.barcode` and `document.unit`; its *Barcode* column held the catalog record ID.
- A run's title and source read in the viewer's language (*spuštěno ručně*, *od Pluginy*), runs made
  before included.
- A catalog run says how many records it stored in and dropped from the mirror, instead of *nothing
  changed*.
- A paused schedule reads as one line, and MZK's shipped mirror schedules give their reason in Czech
  with the real duration.
- *Ways in* names each login in the viewer's language, says when it maps no claims, and *Explore
  relationships* shows who signs in through it.

## [1.0.0-rc7] - 2026-12-09

### Added

- A system announcement above every page and on the login page.
- *Started by* can filter by *Me*, and new installations notify people when tasks they started
  finish.

### Fixed

- Catalog search asks for at least three characters and shows the first 50 results, with an exact
  catalog number first.
- ClickHouse corrects its memory tracker from the memory it really uses, so it no longer refuses
  writes as over its limit while well under it; HyperDX's traces sort by their own timestamp.
- A new VERA has the predefined document properties; the Aleph adapter reads page counts written as
  `stran`, leaves, brackets, ranges and supplements.

## [1.0.0-rc6] - 2026-12-09

### Added

- Preferences can send a test browser notification, and a task notification links directly to its
  first file for download.

### Fixed

- A plugin that parses XML, such as the Aleph catalog adapter, runs inside VERA: its isolated
  class loader took only `java.*` and `javax.*` from the JDK, so `org.w3c.dom` was missing and
  every catalog run failed with *The source did not answer*.
- A fresh installation now has its Overall intention, so list and category views can count work.
- Opening the same watchlist concurrently no longer fails while creating its viewer row.
- Push registration replaces a browser subscription when its VAPID key differs from the current key.
- Plugin instance creation reports the right enabled message; required configuration errors use the
  field label and have room below the input.
- Login plugin drawers show the OpenID Connect callback address and provide a Copy button.

## [1.0.0-rc5] - 2026-12-09

### Added

- A new VERA comes with system watchlists for each role.
- Plugin settings now offer fixed choices, export field pickers, a jq input field list and *Try on
  a document*, plus suggested document types from the catalog.
- A sort choice on Documents and Requests.

### Fixed

- Validations filtered by review state no longer fail on an installation with no categories yet.
- A menu opened from a button, such as a filter's values, is as wide as its items need, not only
  as wide as the button.
- Export sits in the list toolbar on every page; adding documents to a list picks the list by
  searching and asks the server about that list only.
- Several people proposing the same new document at the same moment no longer end one of the
  proposals in a server error: the document's derived values are rewritten one at a time.
- ClickHouse no longer profiles its own queries into `system.trace_log`.
- Taking documents into a list, the list pool, watchlist matching and exports no longer make
  several queries per document (an intake of 17,000 documents took minutes).
- Local accounts seed sign-up as `false`; SMTP TLS help and save-time checks accept only `starttls`, `tls` or `none`; Mail's Copy sender is a switch; JqCustody explains its condition; PriorityThenMix has no configurable order to get wrong.

### Changed

- Digitization lists show open lists first, newest first.
- CSV and XLSX export profiles use a columns table and optional sort field; the plugin contract is
  now 1.0.
- VERA 1.0.0 starts from a single database schema. A database made by a release candidate is not
  upgraded; install afresh and load your data again.
- Traces are sampled, 10% by default (`observability.traceSampleRatio`).
- The access page is called **User management**.


- The page behind a notification's manage link no longer says it changes only hook emails: it
  also turns off watchlist channels and a watchlist's notifications.
- A login through an identity provider updates the person's name and email, so people loaded by
  the 0.x migration get theirs at their first login.
- Hooks reach askers on document events, local accounts get a set-password link, and VERA's mails
  use the recipient's language; watchlist mail includes a subject and its records. Hook tests show
  the channel's result, untrusted package refusals say so, and catalog rechecks and detected links
  no longer name a user that does not exist.
- The ClickHouse retention Job is named after what it runs: under Argo CD every version rendered
  the same name, and a changed Job could not be applied.

## [1.0.0-rc4] - 2026-12-07

### Changed

- The Helm chart runs HyperDX, ClickHouse, MongoDB and the collector itself. The `clickstack.*`
  and `global.storageClassName` values are gone; configure the stack under `observability.*`.
  An existing install starts with empty telemetry and should delete its `vera-clickstack-*` claims.
- Roles and request custodies are described in each language; existing descriptions are kept as
  English. New installations include Czech and English descriptions for the shipped roles and
  fallback custody.

### Added

- ClickHouse system log tables expire, ClickHouse logs to the console only, and its password is a
  Kubernetes Secret.

### Fixed

- Notification emails and chat messages link to a page that works without logging in.
- With `vera.allowTestPluginKey`, the Helm chart's migration step starts too: it refused the test
  key, so new API and worker pods never came up.
- A login's editor asks for its button's text by name, instead of the server refusing it with a
  message about the instance's name.

### Removed

- `VERA_WATCHLIST_LINK_KEY` / `vera.secret.watchlistLinkKey`; leaving it set does no harm.

## [1.0.0-rc3] - 2026-12-07

### Added

- The Helm chart sets Postgres's resources with `vera.database.resources`.

### Changed

- The Helm chart gives ClickHouse, HyperDX and the collector resource requests and memory limits
  by default; ClickHouse fits its caches to its limit.

## [1.0.0-rc2] - 2026-12-07

### Changed

- Every shipped plugin is version 1.0.0, the first released; their earlier numbers counted
  development before any release.
- Images trust the certificate of the key that signed their plugins; using the test key requires
  `VERA_PLUGIN_ALLOW_TEST_KEY`.

### Added

- Release targets and a maintainer release guide.
- The Helm chart pulls VERA's images from a private registry with `vera.image.pullSecrets`.
- The Helm chart's Ingress takes annotations (`vera.ingress.annotations`), for example for
  cert-manager; by default it lets ingress-nginx pass uploads up to VERA's 32 MB.

### Fixed

- Rebuilding with another key now re-signs the plugin packages.
- The plugin build keeps only the current versions: older packages left in its output went into
  the images and the release tarball beside the current ones.
- The Helm chart installs with `vera.existingSecret`: it checked the empty `vera.secret.*`
  defaults as if it were to make the secret itself.
- The Helm chart's ClickStack volumes use the cluster's default storage class
  (`global.storageClassName`), not ClickStack's `local-path`, which few clusters have.

## [1.0.0-rc1] - 2026-12-02

### Changed

- Redirect identity logins now use a fixed callback URL and retain per-login flow data for the
  provider callback. Identity plugins receive all callback parameters and the configured user id
  claim.

- Running task links in the sidebar, Schedules and Plugins open the run drawer over the current
  page instead of navigating to Tasks. The current URL names the run for direct linking.
- System watchlists have their own administration page. Each person's watchlists, order and
  delivery choices are now under Preferences → Watchlists. The profile menu links directly to
  all four Preferences tabs; language and appearance are set in Display.
- Creating a system watchlist from a current filter can target selected groups and roles as well
  as everyone. Watchlist notification links now open the recipient's Preferences page.

### Added

- Categories now has saved watchlist tabs and filters for kind, custody, mix gaps, document
  count and ready pages. Search covers category names and IDs; matching branches keep their
  ancestors visible for context. Selecting a category keeps the active filter, and detail cards
  fill the available pane width. A Mix of picker shows any visible intention owner's mix across
  the tree and detail, with scoped shares hidden outside that mix's scope; the selection can be
  saved in a watchlist.

- Saved watchlist tabs now follow changes to search and filters. A search that matches no saved
  watchlist appears as "Current search", where it can be saved as a new watchlist or used to
  update one the user may edit. Project dates can be filtered by this, last or next week or
  month, and saved date choices stay relative.

- Projects now shows Proposed, Active, Ended and Rejected as sections instead of a summary
  count line. All start open; each person's open or closed choices are restored on their next
  visit. When a filter leaves one category, its projects appear without a section header.

- Projects now has saved tabs for Proposed, Active, Ended and Rejected, plus the shared filter
  bar. Search covers name and description; filters cover decision, period, pace (Behind pace or
  On track), overlapping project dates, elapsed time in percent and delivered pages. Sections
  show their newest projects first, and the selected tab stays visible on phones.

- Digitization Lists now uses saved watchlist tabs and the shared filter bar. Search accepts
  names and partial IDs; State, attention reasons, and overlapping run dates narrow the list.
  The shared Current tab keeps the former Planned and In progress view, while All shows every
  list. Filter counts reflect the other active filters.

- Hooks now has a searchable, grouped list and a detail pane for subscriptions,
  deliveries that gave up, waiting messages, public previews and delivery history.
  Administrators can create and edit hooks, pause or resume them, retry or discard
  failed deliveries, send waiting messages now, and preview and explicitly send a
  test without saving the editor.

- Digitization Lists, browse: the lists beside the chosen one, each row with its state, run, items, pages and how
  much is delivered, and a line for what needs a look (past its end and not marked Done,
  blocked since listing, review needed after scanning, empty). The pane says where the list
  stands, planned against delivered, what is on it with each item's status and flag, and its
  history; whoever builds lists sees how much is ready to list.
- Digitization Lists, building a list: *New list* and *Edit* open one editor, the list on top
  (name, starts now or on a day, ends, pages against a target) and two panes under it, what is
  on it and what is ready to list. Rows are picked by their checkbox (Shift for a range) and
  moved one at a time or together; the pool filters by category and search and says what
  review still holds back. Everything is a draft until Save, counted as +N −M; taking one off
  returns it to Ready with no reason, and leaving with changes asks first. Saving goes back to
  the list.
- Digitization Lists, *Generate…*: where a list generator is configured, the editor's left
  pane offers it. Give the pages, and optionally the categories; with several generators, pick
  one, each marked rule-based or AI-based. The preview shows the picks and a report (pages
  against those asked, the tolerance, what was re-spread, and which categories are short and
  why); taking it puts the picks on the list, each marked *generated* with its reason, keeps
  what was there, and leaves the report on top. Nothing is saved until Save, which records
  what it was generated with.
- Digitization Lists, acting on a list: *Mark Done…* while it runs (the primary once it has
  ended) and *Delete…* under More, each saying first what happens to the members as the server
  counts it. Done moves everything open to Digitized and fixes the list as history; deleting
  returns the members to the pool, or to Enqueued where a gate now holds them, and is never
  offered on a Done list. Per item, a ⋯ offers *Could not be digitized…* with a message every
  asker reads, *Cancel…* with a reason, and taking it off in the editor.
- Projects: a card for each project that is proposed, running or about to start, with its
  decision and period as two badges, its pace once approved (*On pace*, *Behind pace*), who
  manages it, what it is for, and three bars against its target: time gone, pages planned and
  pages delivered, marked where an even pace would be by today. Across the foot, what waits on
  it: the documents pending in a proposed project and how many have a copy, its lists, its
  members and groups, and what is approved but on no list yet. The ended projects and the
  rejected ones sit in tables below. Staff see the projects they are on, directly or through a
  group.
- Projects, a project's own page: where it stands in words (waiting for a decision, on pace
  or behind with what is on lists and what waits for one, met or short once ended, rejected
  with its reason), the bars against its target, every document proposed into it with its
  decision, the lists carrying what it funded (a deleted one named, no longer counted), the
  iterations it funded with their status, and beside them what it is (manager, decision,
  priority), its members and groups, and its history. On a narrow screen the facts come
  first and the history last.
- Projects, acting on a project: *New project* for staff and up starts one Proposed, its
  creator the manager and only member. The manager (or a dig-curator) edits it, with a warning
  when an approved project's dates or target move, changes its members and groups, hands the
  manager role over, and deletes it while nothing has been proposed into it. Whoever decides
  projects has *Approve…* and *Reject…* on the card and the page: approving picks the priority
  and lists what it approves and the copies it skips; rejecting asks a reason every member
  reads and says which documents stay with others who asked for them. Every change is logged.
- Intentions: what VERA is trying to digitize, as two columns of cards, Targets and Tracking,
  each running, then upcoming, with Ended and Archived folded below and a line counting
  intentions (never pages). A target shows time, planned and delivered against it with the
  even-pace mark, on pace, behind, fully planned, met or how short it ended, and what it needs a
  week; opened, its share of the target per category and the lists starting in its window. A
  tracking card shows the intended mix over the output, the categories out of the ±5 band and
  how much of the mix is unallocated; opened, the drift per category. Under every card, the mix
  it reads and whose it is. The monthly repeat heads Targets; `?i=` opens and marks one
  intention, and on small screens a Targets / Tracking switch shows one column at a time.
- Intentions can be made, edited, archived and deleted. One form sets the funding, one category
  subtree, the mix, a target and the window. The mix either tracks an intention that owns its
  mix (House mix by default) or is the intention's own copy of one. An owner others track can
  switch to tracking only by moving them with it. Before saving, the form says where the
  intention lands, what saving recounts over its whole window and the percentages it would read
  beside the ones it reads now. The counting start is fixed; *Count from another date* makes a
  new intention from the old one. Repeats are made and edited by an admin, from the next
  occurrence on.
- An intention's card starts a list: *Generate a list* shaped by it, *Generate catch-up* with
  the pages a behind-pace target is short, and *Generate correcting list…* on a tracking card out
  of band, which shows per category the pages a correcting list would take, what it leaves short
  and the share after, then opens the list editor with that allocation. Generate takes *Shape
  by* any running intention, which narrows what it draws from to that intention's funding and
  categories and uses its mix.
- Digitization Lists says what each list counts towards, in its row, its pane and while it is
  edited, and reads its fill against one intention's mix. The editor warns when a list will not
  count towards the intention it was generated with, or will stop counting towards one with new
  dates.
- Categories: the category tree beside one category, *All categories* when none is picked. Each
  row carries what *Show* picks, remembered per person: share of parent, of the whole, intended
  against actual with ▲/▼ outside ±5 points, documents, pages or ready; a ⚠ marks a set under
  100 whatever is picked. The shares are the house mix's, read-only, with a link to where it is
  edited. The pane gives the numbers, the children's shares beside what each actually got, a
  leaf's documents, custody granted here and whom it reaches from where, and on *All
  categories* what needs attention. Without access to intentions the tree shows counts and
  custody only.
- Categories, changing the tree: whoever may change a part of it gets *Edit…* (rename, or move
  it with everything under it), *+ Child category* (*+ Top-level category* on All categories,
  for an administrator), *Delete…* on an empty leaf, saying first which mixes lose a share and
  what custody goes with it, and *Grant custody…*, which sets the groups and people holding the
  category, the whole set at once. A curator does all of it only inside the categories they
  hold. A leaf that holds documents is refined instead, in two steps in the pane: name the new
  category, see what moves, and every document moves into it, which takes the leaf's whole share
  in each mix and records the move in each document's history. A category new to a set, or
  moved into one, has no share there; where it left, its share is unallocated and flagged.
- An intention's Mix (`/intentions/…/mix`, *Edit mix* or *Proportions* on its card): the
  category tree with its shares read against its own output, one category in the pane. Whoever
  may edit the mix changes one set at a time with *Edit proportions…*: empty is no share, 0 is
  left out on purpose, over 100 cannot be saved. When other intentions track the mix, saving
  lists every one of them first, and each can *Keep the old mix* on a copy of its own. A
  tracker shows its owner's mix with *Edit [owner]'s mix* and *Detach*, which gives it a copy of
  its own; a scoped intention shows its part of the tree, the rest dimmed.
- Proposals, the suggested category: where a Classifier plugin is configured, the decide form
  opens on the leaf it suggests, with its reason and the plugin that gave it; changing the
  category keeps the suggestion in view with *Use it*. Approving a batch lists each item's
  suggestion and says how many the one category overrides. The approval's history records the
  suggestion and whether it was kept, overruled or overridden. With no classifier, or no
  suggestion, the decider picks as before.
- Tasks: what is running, as cards with progress, errors so far, time left and *Cancel…*, and
  under them the runs that finished, with what started each, how long it took and what it
  changed, linked to where it shows; a failed run carries its reason and *Run again*. Tiles say
  how many run, how many failed in the last 7 days and when the next scheduled run is. Filter
  by state, trigger, plugin and who started it. A run opens in a drawer with its trigger, what
  it changed, its items (all, or only the errors), its log and *Download log*. Runs are never
  deleted by hand; how long they are kept is changed with *Change…*. Without `task.read` the
  page is *My Tasks*, the runs the person started, which they may cancel or run again.
- The sidebar shows *Tasks running* at its foot while something runs: each run with its
  progress, linked to it on Tasks, in the same reach as Tasks. Collapsed to the rail it is one
  dot with the count; nothing is shown while nothing runs.
- Schedules: what runs by itself and when. A timeline over the next 24 hours, 7 days or month
  draws a dot per run, a band where runs are too dense to show, and hatching where a schedule
  is paused. Under it, each schedule with how often it runs, what it does when the previous run
  is still going, its last run (linked to Tasks) and its next. *New schedule* and *Edit* set the
  plugin, a name, Repeat (every N minutes, every N hours, daily, weekly, monthly; every 5
  minutes is the shortest) and the overlap, showing the next three runs; *Delete schedule…* says
  its runs stay. *Pause…* asks why, and the reason shows on the row until *Resume*. *Run now*
  starts a run by hand and leaves the schedule as it was. Intention repeats are listed too, with
  *Edit on Intentions*.
- Users & Groups: roles, users, and groups with proposal custodies in three columns, the user
  in the middle. Selecting any of them lights up what it is connected to, says how on each
  (*by hand*, *mapped*, *member*, *via Periodicals Curators*) and draws the links, dashed where
  a role is only mapped or a custody comes through a group; the record opens underneath. A
  user's record gives each role and how it is held, how they sign in and when they last did,
  their groups, the category and proposal custody and projects they hold and through what, and
  every permission with the roles it comes from; somebody with no role says *No access yet*. A
  role's record gives who holds it and how, the identity providers that map it, what it
  includes, and its grants with their scope. A group's says what adding somebody gives them,
  never a role. A custody's says who decides its proposals, who only sees them and whom no
  role reaches, and which rule places proposals in it. Search and *Show* (people, agents, no
  role yet) narrow the columns; a phone has a tab for each.
- Users & Groups, changing access (with `access.manage`): *New role* and *Edit grants…* set a
  scope for each permission, only those it takes, *own* for a person's own records; a role
  people hold asks once more before saving, listing what changes and what each holder actually
  gains or loses. *Duplicate* copies a role; *Delete…* says what each holder keeps and which
  identity mappings stop giving anything. A person's *Roles…* sets those held by hand and says
  which are mapped and follow the provider; *Groups…* says what each group gives; *Link
  identity…* adds another way to log in. *New local account* is for somebody with no
  institutional account. Groups and proposal custodies are created, renamed and given members,
  saying what each member gets or could do; deleting a custody says how many of its proposals
  land in the Fallback. Nothing may leave nobody able to manage access.
- Shared watchlists have an audience: everyone who opens the view, or some groups and roles. A
  watchlist tab's *Share…* (for those who manage shared watchlists) picks it and says first how
  many people it reaches, how many in it cannot open the view, and how many already keep the
  same filter as their own; *Only me* takes it back. Users & Groups lists the shared
  watchlists beside groups and custodies, with their filter, audience and the people they
  reach, and *Share…*, *Rename…*, *Edit filter* and *Delete…*; selecting a role, group or person
  lights up the watchlists shared with them, and their records say which.
- Plugins: one table grouped twice, each type (catalog adapter, registry, harvester…) with what
  it does, which folds away, then each implementation with its version, what it does and the
  chips for what it supplies, then its instances with their configuration (never a secret), what
  they serve on a large screen, when they run, their last run and whether they are enabled. An
  implementation with no instance says it does nothing yet. *Type*, *State* and the search
  narrow it. An implementation opens its contract in a drawer: properties and their tiers, a
  registry's mapping (Unmapped on purpose), an agent, rules, identifiers, what an instance is
  configured with, the versions installed and its instances. An instance opens its
  configuration, the login settings of an identity (button, order, the role a new user gets,
  the claims it maps to roles) or the custodies a custody rule places into, when it runs with
  its schedules (edited on Schedules), its recent runs from Tasks and *Run now*. Links from
  Tasks and Users & Groups open the instance.
- Plugins, changing them (with `plugin.configure`): *New instance…* from an implementation, and
  *Edit configuration…*, ask for a field per key its version is configured with (a secret is
  never shown; blank keeps it) and what it serves; an identity also sets its login button, its
  order, the role a new user gets, *match by email* and the claims it maps to roles. *Disable…*
  and *Delete…* say first what stops, by kind and as the server counts it: the last generator
  takes Generate with it, an identity names who signs in through it, a custody rule how many
  open proposals are placed again; deleting takes its schedules too and keeps its runs. The
  last way to log in is never switched off. *Move to v…* says what the newer version adds and
  retires before an instance moves. *Upload plugin code…* (and *Upload a new version…*, with
  `plugin.upload_code`) reads the package's descriptor first, saying what it adds and retires
  against the version installed, or that it was built for a contract VERA does not run, then
  installs it; no instance moves with it.
- Documents Validations groups its list by category or by defect.
- Frontend application shell: permission-driven sidebar that expands on hover when collapsed,
  page header and responsive master–detail layout.
- Documents view against an MSW mock API: search, quick fields and filter chips with facet
  counts in the URL, the status filtered by its stored dimensions, slice-by-slice loading,
  cards or table rows by the list's own width, grouping by batch or project, and watchlists
  as tabs.
- Shared watchlists: every staff member sees them, and only holders of the new
  `watchlist.manage_shared` permission create, change, rename or delete them. A watchlist is
  saved new from "+" and its changes are saved, or discarded, on its own tab.
- A filter is saved as one watchlist only: saving it again, as personal or shared, is
  refused with the name of the watchlist that holds it, and a personal watchlist is shared in
  place from its tab.
- The document detail as cards, following the demo: a toned note on what holds the record
  (such as Review needed with its outstanding defects), its facts, who asked, existing
  copies, defects, adding, digitization, earlier iterations, the catalog record and the
  history; a requester reads their own ask in public words.
- Propose: one dialog holding one list of items, typed, pasted or from a file, each checked
  against the catalog and VERA as it lands, then submitted as a request or, for several, one
  batch; a curator may approve the new ones at once.
- Proposal Review on the mock API: proposal custodies with members and the fallback, one row
  per document within the decider's custody, its filters with facet counts, grouping by batch
  or requester, and approve, approve as rescan, decline and bulk approve over every asker at
  once, written to the status log.
- The Proposals view: one row per document awaiting a decision with why it is there (a copy,
  checks still running, the project, the askers' reasons), Decision and Proposal custody on
  the bar and the other fields as chips, grouping by batch or by requester, watchlist tabs,
  and the proposal beside it as cards: who asked, where it was placed, existing copies, the
  catalog record and the history. Documents links a pending document straight to it.
- Deciding a proposal from its pane: approve with a category and a priority, pre-filled from
  the project when it came after the project's approval; approve as rescan with a note when a
  copy exists; or decline with what every asker is told and an internal note. One decision
  covers every asker.
- Bulk approve from a batch's header in Proposals: one category and priority for what the
  batch can take, each item untickable, with rescans and items still being checked listed as
  left out. New proposals from Propose show in Proposals at once.
- More ▾ in a document's pane: relink it to another catalog record (clearing a missing-record
  defect), reclassify its category and priority before it is scanned, warned when the new
  category hands it to another custody, and set or change where its scan is available, which
  makes it Published. Each is offered only to those whose grant reaches the document's
  category, and a refusal shows in the dialog.
- An administrator retries a batch's failed additions from its header in Documents grouped by
  batch: each goes back to being added, its attempt counted and logged.
- Documents filters by page count and by the day it was asked for: *Advanced…* sets either as a
  range with open ends (with *Last 7 days* and *This month*), a panel under the bar on a large
  screen and a dialog on a notebook; on a tablet the range shows as a chip that can be removed.
- On a phone the filter bar is the search and one *Filter* button counting what is set; it opens
  a sheet with every field's values and counts, Mine, the ranges and *Clear all*.
- *Message askers…* in a proposal's pane writes to everyone who asked for it, in the person's
  own mail or Slack: the dialog shows who it reaches, names who the chosen one cannot reach,
  and opens it pre-filled with the record and a link back. VERA keeps none of the text, and
  the action is absent when no Message plugin is enabled.
- Proposals filters by the day it was asked for: *Advanced…* sets *Asked* as a range of days,
  matching a document when any of its asks falls within it, and a watchlist keeps it.
- The Documents Validations view: one row per item in the curator's category custody that a
  defect holds or a rule forbade, what needs review first, most urgent, longest waiting, each
  with why it is there (the defect verbatim or how many, what was already accepted, the denial,
  the rule, or *Found after digitization*). Review and Category on the bar, Defect, Priority,
  Project and *Waiting since* as further filters, watchlist tabs with *Review needed*, *Page
  counts* and *Denied in review* shared. Documents' *Resolve in Documents Validations* opens the
  item there.
- An item's pane in Documents Validations: a note on what holds it (the denial and over which
  defects, found after digitization, accepted, or the rule that forbade it), its facts, each
  outstanding defect with its internal text and what askers read, and a fix in place: *Enter
  page count…*, *Correct 260$c…* or *Relink…*. A fix runs the checks again; a defect they no
  longer find needs no verdict, and an item with nothing left says so where it was. A denied
  item shows its defects to fix, and the defects already accepted sit in their own card with
  who and when.
- Ruling on an item in Documents Validations: *Accept it* (or *Accept all n*) with an optional
  note, *Deny…* picking which defects are substantial with what every asker reads following the
  pick, and *Revoke* on the accepted defects, which returns the item to review. More ▾ holds
  *Reclassify* (an item moved outside the curator's custody is handed over) and *Cancel…* with
  its reason. Accepting makes an item Ready once every gate passes; a denial or a revocation
  takes a Ready item back.
- The *Forbidden* filter in Documents Validations shows what a rule forbade in the curator's
  custody, with what the rule said; nothing there acts on it, and *Message admins…* writes to
  those who may overrule it.

### Changed

- A project's target, planned, delivered and pace are now those of its own intention, made with
  the project and named after it, counting what the project funds over the project's dates.
  The project form still sets the target, which may now be left empty, and says what new dates
  do to the planned and delivered pages before saving. The intention appears on Intentions
  once the project is approved, is archived with a rejected project and deleted with an empty
  one; there, only its categories and mix are edited. The project page no longer lists other
  intentions that count the same money, nor says *No intention yet*.
- Custody granted to a person directly now counts, as custody through a group does: in the
  mock data the curator who holds Maps directly reviews and acts on it in Documents
  Validations.
- Cancelling an item that is on a digitization list takes it off the list, from any view; it
  stops counting as planned and, resumed, returns to the pool rather than to the old list.
- Filters have no *Advanced…* any more: Pages, Asked and Waiting since are added from
  "+ Add filter" like any other field, as a chip reading "any" that opens its range. A date
  offers *Last 7 days*, *Last 14 days*, *Last 30 days* or *This month*, which a saved watchlist
  keeps relative, or two days of your choice. Pages offers *Under 100*, *100–499*, *500–999*
  and *1,000 and more* before two numbers of your choice. Every screen size can edit a range,
  a phone in its filter sheet.
- A batch's header in Documents counts how far adding it got, each document once by the
  status its row shows: *4 awaiting a decision · 2 declined · 1 forbidden · 3 review needed ·
  12 being added · 3 could not be added · 28 added*. A batch just retried or just arrived no
  longer reads as all added, what a rule or a review holds no longer reads as being added, and
  the parts add up to the batch.
- A proposal not yet decided reads *Awaiting a decision* on its row, in Proposals and in its
  ask, as its batch's header does, instead of *Awaiting review*, which is easy to take for a
  review in Documents Validations.
- The mock API refuses with RFC 9457 Problem Details (`application/problem+json`), adding a
  stable `code` and, for a rejected body, the fields it got wrong. A refusal in a dialog now
  says the server's reason where the action has no words of its own for its code.
- Rechecking a document and entering its page count take the new `iteration.recheck`
  permission, which curators hold within their custody and administrators everywhere. The
  catalog link in Validations is the one the catalog adapter plugin gives, and absent when it
  gives none.
- Documents' *Restricted* filter is called *Forbidden*, and Documents Validations has the same
  Yes / No field in place of Forbidden among the review states, so "any" review now means every
  reviewable item and forbidden ones are one pick away.
- Documents Validations: one Defects card with outstanding, denied and accepted defects in
  sections. Nothing is corrected in VERA but the page count: the catalog record opens from the
  pane, and **Recheck**, beside Accept and Deny, reads it again and clears what was repaired.
  Entering a page count runs the checks again by itself. Accept offers a pick of which
  defects to accept when there is more than one, all ticked to begin with.
- Status badges read in words, such as *Review needed* and *Denied in review*, instead of
  the stored value.
- A view reopens on the watchlist tab, or "All", that the person last opened there,
  remembered per person and per view. In Proposals "All" now shows every
  decision, and a shared "Awaiting a decision" watchlist leaves out the declined and withdrawn.
- The remembered tab is kept with the person's settings on the server (`/session/settings`),
  so it follows them to another device; the mock server keeps those settings across reloads.
- The record docks beside the list from 768px, the whole small tier, as the tablet demo
  draws it; only the phone opens it as a sheet.

- Below 1280px the separate top bar is gone: ☰ sits before the page title and opens the
  sidebar, with the page's actions on the right of the same line. Nothing is fixed at the bottom
  of a phone screen.
- At the large tier (1600px and wider) the type steps back to 15px, as designed.
- Declining a proposal opens a dialog with what every asker is told and an internal note;
  closing it with text typed asks to discard first, and a refusal shows in the dialog with the
  text kept. On a phone a dialog fills the screen.
- A page shows at most three action buttons, two on the small tier and one on a phone; the rest
  are under "…", and an irreversible action is never the filled button on a phone.

- The page header no longer repeats the list's count under the title.
- Bulk approve takes the whole batch on the server, however many it asked for, but what was
  unticked: its dialog loads the batch as it scrolls, lists rescans and items still being
  checked in place as left out, fills the screen on a phone and says on its result what moved
  to Documents and what stays.

### Removed

- *Relink catalog record*, from Documents' More ▾ and from Validations: a document's catalog
  record never changes. A record repaired in the catalog is picked up when the checks run
  again.
- **Breaking:** `iteration.edit_descriptive`, and with it editing descriptive metadata in VERA:
  it is repaired in the catalog. Staff no longer hold a grant for it.

## [0.1.0] - 2026-10-02

- Initialize the frontend workspace.
