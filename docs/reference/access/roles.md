# Roles

A role is a named bundle of grants ([permissions](permissions.md)), with proposal and list limits.
VERA ships six roles. They are ordinary roles: editable, deletable, and nothing marks them
apart from roles created later except that they came with the installation.
Names and descriptions are stored in each language the library uses.

## The rules

#### ROLE-bundle

A role is a set of grants. Roles are bundles, not a ladder: one does not stand above another,
and a person holding two holds both.

*Why:* the role is the unit of change. What a curator may do is defined once, and changing it
reaches every curator.

#### ROLE-held-by-people

Roles are held by people: by hand, or mapped by an Identity instance at login
([ACCESS-role-ways](people.md#access-role-ways)). A group never gives a role.

#### ROLE-union

A person's grants are the union of their roles' grants, each permission at its widest scope
([SCOPE-widest](scopes.md#scope-widest)).

#### ROLE-shipped-editable

The shipped roles can be edited and deleted like any other. Their names are their IDs.

#### ROLE-name

A role's name is lower-case words joined by hyphens (`dig-curator`), and unique. A name typed
otherwise is normalised: trimmed, lower-cased, spaces become hyphens.

#### ROLE-limits

A role sets limits on proposing and planning:
- the items per submission;
- the accepted items per person per calendar day.
- the items on a digitization list.

`null` means unlimited. For each proposal limit, among the person's roles that grant
`request.create`, the highest number applies, or unlimited if any of them sets `null`. For the
list limit the same rule applies among roles granting `list.create`. Roles without the relevant
permission do not count.

#### ROLE-library-day

The daily limit counts by the library's calendar day, in the library's time zone
(`Europe/Prague`).

#### ROLE-includes

A role includes another when it holds every grant of the other at least as wide. User management
names only the nearest included roles: *admin includes dig-curator*, not every role below it.

#### ROLE-delete

Deleting a role takes it from everyone who held it; they keep their other roles. A mapping that
still names it gives nothing until its Identity instance is changed on Plugins. The impact is
shown before deleting: the holders and what they keep, the mappings, and whether anyone could
still manage access.

## The shipped roles

#### ROLE-shipped

VERA installs `reader`, `staff`, `project-user`, `curator`, `dig-curator` and `admin` with the
grants and limits below.


<!-- generated:role-limits -->
| Role | Description | Items per submission | Accepted items per day | Items per list |
|---|---|---|---|---|
| `reader` | Proposes and follows their own requests. Holds only self-scoped grants. | 10 | 100 | — |
| `staff` | Library staff: the reader grants with a higher daily proposal limit. | 10 | 300 | — |
| `project-user` | Starts projects and runs those they manage; follows the documents and intentions of the projects they are on. | 10 | 300 | — |
| `curator` | Decides proposals in their request custody; validates, classifies and publishes inside their category custody; decides projects. | unlimited | unlimited | — |
| `dig-curator` | Plans the work: lists, intentions, projects. | unlimited | unlimited | 500 |
| `admin` | Everything, at any scope. | unlimited | unlimited | unlimited |
<!-- /generated:role-limits -->

Grants, by scope; an empty cell is not granted.

<!-- generated:role-grants -->
| Permission | `reader` | `staff` | `project-user` | `curator` | `dig-curator` | `admin` |
|---|---|---|---|---|---|---|
| **Requests** | | | | | | |
| `request.create` | own | own | own | own | own | own |
| `request.read_mine` | own | own | project | own | own | own |
| `request.withdraw_own` | own | own | own | own | own | own |
| `request.read` |  |  |  | custody | any | any |
| `request.decide` |  |  |  | custody | custody | any |
| `request.read_ingest` |  |  |  | custody | custody | any |
| `request.retry` |  |  |  | custody | custody | any |
| `request.read_payload` |  |  |  |  |  | any |
| `project.read` |  |  | project | any | any | any |
| `project.create` |  |  | any | any | any | any |
| `project.edit` |  |  | managed | managed | any | any |
| `project.manage_members` |  |  | managed | managed | any | any |
| `project.delete` |  |  | managed | managed | any | any |
| `project.decide` |  |  |  | any | any | any |
| **Iterations** | | | | | | |
| `iteration.read` |  |  |  | any | any | any |
| `iteration.recheck` |  |  |  | custody | custody | any |
| `iteration.classify` |  |  |  | custody | custody | any |
| `validation.approve` |  |  |  | custody | custody | any |
| `validation.deny` |  |  |  | custody | custody | any |
| `validation.revoke` |  |  |  | custody | custody | any |
| `restriction.overrule` |  |  |  |  |  | any |
| `iteration.cancel` |  |  |  | custody | any | any |
| `iteration.resume` |  |  |  | custody | any | any |
| `iteration.publish` |  |  |  | custody | custody | any |
| **Planning** | | | | | | |
| `list.read` |  |  |  |  | any | any |
| `list.create` |  |  |  |  | any | any |
| `list.edit` |  |  |  |  | any | any |
| `list.delete` |  |  |  |  | any | any |
| `intention.read` |  |  | project |  | any | any |
| `intention.edit` |  |  |  |  | any | any |
| `intention.repeat` |  |  |  |  |  | any |
| `mix.read` |  |  |  |  | any | any |
| `mix.edit` |  |  |  |  | any | any |
| `mix.manage` |  |  |  |  |  | any |
| **Categories** | | | | | | |
| `category.read` |  |  |  | any | any | any |
| `category.edit` |  |  |  | custody | custody | any |
| `category.grant_custody` |  |  |  | custody | custody | any |
| **Watchlists** | | | | | | |
| `watch` | own | own | own | own | own | own |
| `watchlist.manage_system` |  |  |  |  |  | any |
| **Properties** | | | | | | |
| `property.<key>.edit` |  |  |  |  |  |  |
| **Administration** | | | | | | |
| `announcement.manage` |  |  |  |  |  | any |
| `task.read_own` |  |  |  | own | own | own |
| `task.read` |  |  |  |  |  | any |
| `task.cancel` |  |  |  |  |  | any |
| `task.schedule` |  |  |  |  |  | any |
| `plugin.read` |  |  |  |  |  | any |
| `plugin.configure` |  |  |  |  |  | any |
| `plugin.upload_code` |  |  |  |  |  | any |
| `plugin.run` |  |  |  |  |  | any |
| `hook.read` |  |  |  |  |  | any |
| `hook.configure` |  |  |  |  |  | any |
| `property.define` |  |  |  |  |  | any |
| `access.read` |  |  |  |  |  | any |
| `access.manage` |  |  |  |  |  | any |
<!-- /generated:role-grants -->

What each one is for:
- **`reader`** — external users (researchers, patrons): propose and follow their own requests.
  Their only sidebar entry is *My Documents*.
- **`staff`** — library staff: the same grants as `reader` with a higher daily limit.
- **`project-user`** — runs projects, with the staff limits: the reader's grants, starting
  projects and running those they manage, the intentions of the projects they are on, and their
  documents on *My Documents*, in public detail.
- **`curator`** — decides proposals in their request custody; validates, classifies, cancels,
  publishes and retries failed additions in their category custody; decides projects, and runs
  those they manage.
- **`dig-curator`** — plans the work: digitization lists, intentions, mixes and every project.
  In their custody it has the curator's acts too, and it cancels and resumes anywhere.
- **`admin`** — everything at `any`, including what no other role has: overruling restrictions,
  reading ingest payloads, archiving mixes, repeats, system watchlists, tasks, plugins, hooks and
  access.
