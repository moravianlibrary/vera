# VERA 1.0.0 — Administrator guide

VERA decides what the Moravian Library digitizes next and keeps track of why. Readers, staff and
projects propose documents from the catalog, curators decide on the proposals, planners turn the
approved work into digitization lists for the scanners, and VERA follows each document until it is
published in Kramerius.

This guide is for the person who runs and configures VERA **inside the application**: the holder
of the *admin* role. It goes task by task: who may do what, how people log in, which plugins
connect VERA to the catalog, the registries and the mail server, how notifications are sent, and
what runs in the background.

Installing VERA on servers (Helm, Docker Compose, bare metal), backups, upgrades and the
deployment secrets are not covered here. They are in
[INSTALLATION.md](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md) and in the
separate installation manual.

Labels in *italics* are the labels VERA shows on screen in English. If you use VERA in Czech, see
the Czech version of this guide.

---

## 1. Before you start

### 1.1 The first login

The first administrator is created when VERA is installed on an empty database, from the email and
password given at installation (see [INSTALLATION.md, chapter 7](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#7-the-first-login)). The account is a local account
and holds the role *admin*.

1. Open VERA's address. The login page *Log in to VERA* appears.
2. Under *Log in with a VERA account*, enter the first administrator's email as *Username* and the
   password, and choose *Log in*.
3. VERA opens your first page in the sidebar.

![The login page with the language choice and the local account form](images/login-page.png)
*The login page: one entry per enabled login, and the Language choice.*

If you see *No access yet*, the account holds no role; if the login is refused with *This account
is suspended*, somebody suspended it (see [Troubleshooting](#10-troubleshooting)).

Somebody must always be able to manage access: VERA refuses any change that would leave nobody
holding the permission `access.manage` (by editing or deleting a role, or by changing someone's
roles). Give a second person the *admin* role early, so the library does not depend on one account.

### 1.2 What a new VERA contains

| Where | What is there |
|---|---|
| *Plugins* | every shipped plugin implementation, and these instances: *Local accounts* (enabled, sign-up off), *Mail server* (disabled), *Mail* (disabled), and two export profiles, *For scanning* (CSV) and *Overview* (XLSX), both enabled |
| *User management* | you, the six shipped roles and the *Fallback* request custody |
| *Tasks* | run retention of 90 days, failed and cancelled runs 365 days |
| *System watchlists* | 13 watchlists for the roles, such as *Awaiting a decision* (Requests), *Current* (Digitization Lists), *My finished tasks* and *Failed in the last 7 days* (Tasks); the user guide lists them all in section 14 |
| *Intentions* | the *Overall* intention (*Celkový výstup*): counts all work, with no target and no end |
| *Properties* | the predefined *Page count*, *Material type*, *Shelf mark* and *Title* |
| elsewhere | no categories, projects, documents or schedules |

The MZK installation seed adds catalog instances with their mirror schedules paused; the generic
installation seed does not add catalogs.

### 1.3 Your pages

The sidebar is one flat list. With the *admin* role you see every entry. The pages this guide uses
are in bold.

| Entry | What it is for |
|---|---|
| *My Documents* | what you asked for yourself |
| *Documents* | approved work, in staff detail; also failed additions, grouped by batch |
| *Requests* | proposals waiting for a decision, and declined ones |
| *Validations* | documents held by defects or restrictions |
| *Digitization Lists*, *Projects*, *Intentions*, *Category mixes* | planning |
| **Categories** | the category tree and category custody |
| **Tasks** | every background run |
| **Schedules** | what runs by itself |
| **User management** | users, roles, groups, request custody, ways in |
| **Plugins** | plugin implementations and instances |
| **Properties** | the properties of documents and attempts |
| **Hooks** | messages sent out when something happens |
| **System watchlists** | shared saved filters and who sees them |
| **System announcement** | a strip for everyone above every page and on the login page |

The user menu at the foot of the sidebar holds your name, *Preferences* (*Watchlists*,
*Notifications*, *Display*, *Account*), the appearance choice and *Sign out*. While one of your
runs is going, the sidebar foot shows it (*Tasks running*); selecting it opens the run.

A person who opens a page their roles do not include sees *You cannot open …*. Actions a person may
not use are not shown at all, rather than shown disabled. When you check what someone sees, look at
their roles, not at your own screen.

### 1.4 The language

VERA speaks Czech and English.
- On the login page, *Language* switches the language before logging in. The choice replaces the
  one the person had.
- After logging in, each person changes it in *Preferences → Display → Language*. The language
  belongs to the person and follows them to any browser.
- Names that people give records are kept in both languages: roles, request custodies, plugin
  instances, categories, properties, schedules, watchlists. An editor shows the name in the language
  in use; *Add Czech name* / *Add English name* adds the other. A record shows its name in the
  viewer's language, otherwise in English.

Fill both languages when you name something that other people see, such as a role description or
the login button text.

### 1.5 Setting VERA up, in order

Each step needs the one before it. The detail is in the chapters that follow.

| Step | Where | Section |
|---|---|---|
| 1. Mail server | *Plugins* → *Mail server* | [4.7](#smtpmailer-delivery-channel) |
| 2. Logins: local accounts, your library's OpenID Connect | *Plugins* | [3](#3-logins) |
| 3. Catalog adapters and their mirror schedules | *Plugins*, *Schedules* | [5.1](#51-the-catalog) |
| 4. Registries (Kramerius) and validation (MARC comparator) | *Plugins*, *Schedules* | [6](#6-validations-and-their-rules) |
| 5. Category tree and category custody | *Categories* | [5.2](#52-categories) |
| 6. Groups, request custodies, Custody rules, Fallback members | *User management*, *Plugins* | [2.4](#24-groups), [2.5](#25-request-custody) |
| 7. Classifier and properties | *Plugins*, *Properties* | [5.3](#53-properties) |
| 8. List generator | *Plugins* | [4.7](#prioritythenmix-list-generator) |
| 9. Message, hooks, entry links | *Plugins*, *Hooks* | [7](#7-hooks-and-notifications) |
| 10. People and their roles | *User management* | [2.3](#23-users) |

---

## 2. Access: users, roles, groups and custody

VERA separates two questions:
- **what a person may do** comes from their **roles**. A role is a set of grants; a grant is a
  permission at a scope;
- **what they may do it to** comes from **custody** and **project membership**: request custody
  (which proposals they decide), category custody (which approved work is theirs) and the projects
  they are on.

A **group** carries responsibility (custody, project membership), never a role. A person gets
capability only through a role given to them.

### 2.1 The User management page

*User management* has five views:

| View | What it lists |
|---|---|
| *Users* | people and agents (plugins that propose like a person), their roles, groups and access |
| *Roles* | the roles, their grants and holders |
| *Groups* | the groups, their members, and what joining gives |
| *Custody* | request custody sets and category custody |
| *Ways in* | the enabled logins, how many people use each, and their default role |

Select a record to see its detail: what a person may do and **how they came to it** (*by hand*,
*mapped by …*, *via* a group). *Explore relationships* shows the record's links to the others.

![User management, a user's record with roles and how they are held](images/access-user-record.png)
*A user's record: roles with their source, groups, request custody, category custody, projects.*

Viewing this page needs `access.read`; changing anything on it needs `access.manage`.

### 2.2 Roles

#### The shipped roles

VERA installs six roles. They are ordinary roles: you can edit or delete them like any other. A
role's identifier is its name in lower case with hyphens (`dig-curator`); its display names and
description are kept in each language.

| Role | Czech name | For | Items per submission | Proposals per day | Items per digitization list | Rows per export |
|---|---|---|---|---|---|---|
| `reader` | Čtenář | readers and researchers: propose and follow their own requests; only *My Documents* | 10 | 100 | — | 1 000 |
| `staff` | Zaměstnanec | library staff: the reader's grants with a higher daily limit | 10 | 300 | — | 1 000 |
| `project-user` | Projektový pracovník | starts projects and runs those they manage; follows the documents and intentions of their projects | 10 | 300 | — | 1 000 |
| `curator` | Kurátor | decides proposals in their request custody; validates, classifies, cancels, publishes and retries failed additions in their category custody; decides projects | unlimited | unlimited | — | 1 000 |
| `dig-curator` | Digitalizační kurátor | plans the work: lists, intentions, mixes and every project; in their custody also the curator's acts; cancels and resumes anywhere | unlimited | unlimited | 500 | 5 000 |
| `admin` | Správce | everything, at every scope | unlimited | unlimited | unlimited | unlimited |

"—" means the role does not grant the permission the limit applies to, so the limit does not count.

#### Scopes

A grant's scope says which records the permission reaches. The role editor offers each permission
only the scopes it accepts.

| Scope (on screen) | Reaches |
|---|---|
| *own* | the holder's own records (what they asked, runs they started); no scope to choose |
| *in custody* | records in the holder's custody: a proposal in one of their request custodies, or a document or category in their category custody (or below it) |
| *in projects* | records of projects the holder manages, is a member of, or is in through a group |
| *managed projects* | projects the holder manages |
| *all* | every record |

A person's grants are the union of their roles: each permission at the widest scope any of their
roles gives. There is no "deny".

#### What each shipped role grants

The permissions are grouped as in the role editor. Codes are shown because the role editor and
refusal messages use them.

| Permission | What it lets you do | reader | staff | project-user | curator | dig-curator | admin |
|---|---|---|---|---|---|---|---|
| **Requests** | | | | | | | |
| `request.create` | raise a proposal | own | own | own | own | own | own |
| `request.read_mine` | My Documents | own | own | in projects | own | own | own |
| `request.withdraw_own` | take back my own ask | own | own | own | own | own | own |
| `request.read` | other people's requests | | | | in custody | all | all |
| `request.decide` | approve or decline a proposal | | | | in custody | in custody | all |
| `request.read_ingest` | ingest detail: batch, failure text | | | | in custody | in custody | all |
| `request.retry` | ingest again | | | | in custody | in custody | all |
| `request.read_payload` | raw responses | | | | | | all |
| `project.read` | see projects | | | in projects | all | all | all |
| `project.create` | start a project | | | all | all | all | all |
| `project.edit` | edit a project | | | managed | managed | all | all |
| `project.manage_members` | who is on a project, and its manager | | | managed | managed | all | all |
| `project.delete` | delete a project with no proposals | | | managed | managed | all | all |
| `project.decide` | approve or reject a project | | | | all | all | all |
| **Iterations** | | | | | | | |
| `iteration.read` | other people's documents | | | | all | all | all |
| `iteration.recheck` | read the record again and rerun the checks | | | | in custody | in custody | all |
| `iteration.classify` | category and priority, after approval | | | | in custody | in custody | all |
| `validation.approve` | accept the outstanding defects | | | | in custody | in custody | all |
| `validation.deny` | refuse, with a reason | | | | in custody | in custody | all |
| `validation.revoke` | take an approval back | | | | in custody | in custody | all |
| `restriction.overrule` | lift a restriction | | | | | | all |
| `iteration.cancel` | stop work, with a reason | | | | in custody | all | all |
| `iteration.resume` | restart stopped work | | | | in custody | all | all |
| `iteration.publish` | set the link where the scan is available | | | | in custody | in custody | all |
| **Planning** | | | | | | | |
| `list.read` | see digitization lists | | | | | all | all |
| `list.create` | build a list, generators included | | | | | all | all |
| `list.edit` | membership and dates | | | | | all | all |
| `list.delete` | return a list's members to the pool | | | | | all | all |
| `intention.read` | see intentions | | | in projects | | all | all |
| `intention.edit` | create and edit intentions | | | | | all | all |
| `intention.repeat` | repeating intentions | | | | | | all |
| `mix.read` | see mixes | | | | | all | all |
| `mix.edit` | create mixes and edit proportions | | | | | all | all |
| `mix.manage` | archive mixes, choose the Primary mix | | | | | | all |
| **Categories** | | | | | | | |
| `category.read` | see the tree | | | | all | all | all |
| `category.edit` | rename, move, refine | | | | in custody | in custody | all |
| `category.grant_custody` | bring somebody onto a branch | | | | in custody | in custody | all |
| **Watchlists** | | | | | | | |
| `watch` | save watchlists | own | own | own | own | own | own |
| `watchlist.manage_system` | system watchlists and who sees them | | | | | | all |
| **Properties** | | | | | | | |
| `property.<key>.edit` | enter a property by hand, one per property | | | | | | |
| **Administration** | | | | | | | |
| `task.read_own` | the tasks I started, and cancelling them | | | | own | own | own |
| `task.read` | everybody's tasks, and Schedules | | | | | | all |
| `task.cancel` | cancel somebody else's run | | | | | | all |
| `task.schedule` | edit schedules and retention | | | | | | all |
| `plugin.read` | see plugins | | | | | | all |
| `plugin.configure` | configure instances | | | | | | all |
| `plugin.upload_code` | install plugin code | | | | | | all |
| `plugin.run` | run a plugin now | | | | | | all |
| `hook.read` | see hooks | | | | | | all |
| `hook.configure` | edit hooks | | | | | | all |
| `announcement.manage` | set or remove the system announcement | | | | | | all |
| `property.define` | define properties | | | | | | all |
| `access.read` | see users, groups and roles | | | | | | all |
| `access.manage` | change them, roles included | | | | | | all |

`property.<key>.edit` is created with each property you define (see [5.3](#53-properties)); no
shipped role holds one until you give it.

Some permissions need another one in the same role (for example `request.decide` needs
`request.read`, `plugin.configure` needs `plugin.read`). The role editor ticks what is needed when
you tick a permission, and refuses a role that misses one.

#### Limits

| Limit (role editor) | Meaning |
|---|---|
| *Items per submission* | the most items in one proposal submission |
| *Proposals per day* | accepted items per person per calendar day of the library (Europe/Prague) |
| *Items per digitization list* | the most items on one digitization list |
| *Rows per export* | the most rows in one export |

Each limit has a "no limit" choice (*No per-submission limit*, *No daily limit*, *No list size
limit*, *No export row limit*). When a person holds several roles, the highest limit applies, or no
limit if one of the roles has none. For the proposal limits only roles that grant `request.create`
count; for the list limit only roles that grant `list.create`.

#### Creating or editing a role

1. Open *User management* → *Roles*.
2. Choose *New role*, or select a role and choose *Edit grants…* (or *Duplicate* to start from a
   copy).
3. Fill *Name* (for example `maps-curator`; VERA lower-cases it and turns spaces into hyphens) and
   *What it is for*. Add the other language with *Add Czech name* and *Add Czech description*.
4. Tick the permissions and pick each one's scope.
5. Set the limits.
6. Before saving, VERA lists the change and **whom it reaches at once**: who gains and who loses
   which permissions. Choose *Create role* or *Save role*.

![The role editor with permissions, scopes and limits](images/role-editor.png)
*The role editor: grants grouped by area, a scope per permission, limits at the bottom.*

A new role does nothing until you give it to somebody, or an OpenID Connect mapping names it.

#### Deleting a role

Select the role and choose *Delete…*. VERA first shows who holds it and what each keeps, and which
login mappings name it. Holders lose what only this role gave them; a mapping that names it gives
nothing until you change it on *Plugins* (the instance shows a warning). Deleting is refused if
nobody could then manage access.

### 2.3 Users

#### How people appear

- People with a library account appear by themselves at their **first login** through an OpenID
  Connect login. They get that login's default role and whatever its mappings give.
- People without one get a **local account**: created by you, or by themselves when sign-up is on.
- **Agents** are plugins that propose like a person (shown under *Agents*). They are created with
  their plugin and never log in.

A person who holds no role sees only *No access yet* and is listed on *Users* as *No role yet*.
Give them a role (at least *reader*).

#### How a role is held

| On screen | Meaning |
|---|---|
| *by hand* | you gave it on *User management* |
| *mapped by …* | a login gave it, as its default role or from a provider group |
| *by hand and mapped* | both; not a conflict: removing the hand-set role leaves the mapped one |

Mapped roles follow the identity provider and are checked again at **every login**. You cannot
change them on *User management*: change them at the provider, or change the mapping on *Plugins*.
To cut someone's access at once, suspend them (below); a mapped role removed at the provider is only
removed at their next login.

#### Giving roles and groups

1. Open *User management* → *Users* and select the person.
2. Choose *Roles…*, tick the roles they hold by hand, and *Save roles*.
3. Choose *Groups…*, tick their groups, and *Save groups*. The dialog says what each group gives
   (custody, projects).

#### Creating a local account

Possible only while the *Local accounts* login is enabled.

1. On *User management* choose *New local account*.
2. Fill *Name*, *Username* (unique among local accounts), *Email* and the *Roles* given by hand.
3. Choose *Create account*.

The account is created without a password, and VERA at once mails a link to set one to the
account's email, in the person's language. The link is valid **1 hour**; whoever misses it uses
*Forgot your password?* on the login form and gets a new one. Both need an email on the account and
a mail channel enabled for *Local accounts*; when the mail cannot go out, VERA says so after
creating the account.

#### Linking a second login

One person can log in several ways and keep one record, one set of roles and one history.

1. Select the person and choose *Link identity…*.
2. Pick the *Provider* (the login) and enter *Their id there* (the value of that login's user id
   claim).
3. Choose *Link*.

The identity must not belong to anybody else. *Unlink* on an identity removes it, but never a
person's last one: suspend them instead.

#### Suspending and restoring

*Suspend…* on a person stops them logging in at once. Their roles are kept but give nothing; their
groups, history and open requests stay. *Restore* gives back what they held. An agent cannot be
suspended.

### 2.4 Groups

A group is a named set of people, such as *Periodicals Curators*. Joining a group can give:
- category custody (granted on *Categories*);
- request custody (membership of a request custody set);
- project membership (on *Projects*).

It never gives a role.

1. *User management* → *Groups* → *New group*. Fill the name and *What it is for*, then *Create
   group*.
2. Select it and choose *Members…*, then *Save members*. The dialog shows what each person added
   gets.
3. Grant it category custody on *Categories*, add it to request custody sets here, and to projects
   on *Projects*.

### 2.5 Request custody

A **request custody** is a named set of people and groups who look after proposals **before** they
are approved. Which proposals are in a custody is never set by hand: it is the answer of the
**Custody rules**, which are plugin instances (*JqCustody*). Each rule is a condition over the
proposal plus the one custody it places matching proposals into. A proposal is in every custody
whose rule matches it.

Membership alone gives nothing: a member decides only with `request.decide` *in custody* and sees
only with `request.read` *in custody* (the *curator* and *dig-curator* roles hold both). The
custody record says so when a member's roles do not reach proposals.

**The Fallback custody** (Czech name *Výchozí*, marked *fallback*) is created at installation. It
holds every proposal no rule placed. It cannot be deleted or renamed. With no members, only
holders of `request.decide` at *all* (admins) see those proposals, so give it members.

To set up request custody:
1. *User management* → *Custody* → *New request custody set*. Fill the name and *What it covers*;
   *Create custody*.
2. Choose *Members…* and add people and groups; *Save members*. The dialog says whether each member
   *would decide* or *would see only*.
3. On *Plugins*, create a *JqCustody* instance whose *Places into* is this custody (see
   [4.7](#jqcustody-custody)). Until a rule names it, the custody holds nothing.
4. Give the *Fallback* members.

When a rule or a custody changes, VERA places every open proposal again, in a run on *Tasks*.
Decided proposals are never moved. Renaming a custody changes nothing about what is placed in it.

**Deleting a custody** (*Delete…*): VERA first shows how many open proposals it holds, how many go
to the Fallback and which rules name it. Its proposals are placed again; a rule that named it
places nothing until you pick another custody (*Plugins* shows a warning).

After approval request custody is over: from then on the document's category decides who looks
after it.

### 2.6 Category custody

Category custody says which approved work is whose. It is granted on *Categories*, not on *Users
management*:

1. Open *Categories* and select a category.
2. Choose *Grant custody…*, add people (*Add a person…*) or groups (*Add a group…*), and *Save
   custody*.

Custody of a category covers every category below it. Custody over the whole tree is not a grant:
it is a role whose permissions are at *all*.

---

## 3. Logins

Each enabled **Identity** plugin instance is one way to log in; the login page shows one entry per
enabled instance, in their order. A form login (local accounts) shows a username and password
form; any other shows a button that redirects to the provider. With only one redirecting login,
there is no login page at all.

*User management* → *Ways in* lists the enabled logins, how many people log in through each, and
their default role. *Default role…* changes it there; *Edit in Plugins* opens the instance.

Every Identity instance has these settings, beside its configuration:

| Setting (instance editor) | What it does |
|---|---|
| *Button on the login page* | the text of its entry, in each language, such as *Log in with library account* |
| *Order on the login page* | its place among the logins |
| *User id claim* | the claim that identifies a person; **fixed once anybody has logged in through it** |
| *A new user gets* | the default role for a first login, or *No role: they see "no access yet"* |
| *Claims it maps to roles* | mappings, one a line, `claim -> role` |
| *Match by email* | a first login whose verified email belongs to an existing user is joined to that user |

### 3.1 Local accounts

The *Local accounts* instance (implementation *LocalAccounts*) is the form login for people without
a library account, and the first administrator's way in. Only one instance of it can exist.

| Field | Default | Meaning |
|---|---|---|
| *Allow sign-up* | off | a switch; on: anyone may create an account on the login page (*Create an account*), verified by email |
| *Minimum password length* | 12 | the shortest password accepted at sign-up and reset |
| *Mail channel* | *Mail server* | the Delivery channel instance that sends verification and password mails |

The shipped instance has the button text *Log in with a VERA account*, user id claim `username`,
default role *reader* and match by email off.

With sign-up on:
- the person gives a name, email, username and password; the account is created unverified with
  the default role, and cannot log in until the link in the email is opened (valid 24 hours);
- an unverified account is deleted after 7 days;
- VERA limits sign-ups to 5 an hour from one address and 3 a day for one email;
- the answers never reveal whether an email already has an account.

Sign-up cannot be on without a mail channel, and the mail channel must be enabled for mails to go
out (see [SmtpMailer](#smtpmailer-delivery-channel)).

### 3.2 OpenID Connect (Keycloak, Google, Azure AD…)

The *OidcIdentity* implementation logs people in through any OpenID Connect provider. Create one
instance per provider.

1. **At the provider**, create a confidential client with the authorization code flow. You give it
   its redirect URI in step 6: the instance's drawer shows it as *Redirect URI*
   (`<VERA address>/api/login/<instance id>/callback`) with a *Copy* button.
2. **In VERA**, open *Plugins*, find *OidcIdentity* and choose *New instance…*.
3. Fill the configuration:

   | Field | Example | Notes |
   |---|---|---|
   | *Identity provider issuer* | `https://sso.library.example/realms/library` | the issuer URL |
   | *Client id* | `vera` | |
   | *Client secret* | | secret: never shown again once saved |
   | *Requested scopes* | `openid email profile` | default `openid email profile` |
   | *Groups claim* | `groups` | default `groups`; the claim that lists the person's groups |

4. Fill the login settings: *Button on the login page* (both languages), *Order on the login page*,
   *User id claim*, *A new user gets*, *Claims it maps to roles*, *Match by email* (see below).
5. Choose *Create instance*. A new instance is **enabled at once** and appears on the login page.
6. Copy the *Redirect URI* from the instance's drawer and enter it at the provider.
7. Log in through it in a private browser window to check it.

At every login through the provider VERA takes the person's name and email from it, so a change at
the provider shows at their next login.

**Choosing the user id claim.** Use a claim that never changes for a person: `sub`, or
`preferred_username` only when usernames are never reused. It cannot be changed once anyone has
logged in through the instance, because every existing user would turn into a new one.

**Match by email.** Turn it on only if the provider verifies email addresses. It lets a person who
already has a record (for example a local account) keep it when they first log in through the
provider.

### 3.3 Default role and mappings

- **Default role** (*A new user gets*): the role a person receives at their first login through
  this instance. A change applies to first logins from then on; people already in keep their roles.
  With *No role*, new people see *No access yet* until you give them a role.
- **Mappings** (*Claims it maps to roles*): one per line, written `group <provider group> -> <role>`,
  for example:

  ```
  group library-staff -> staff
  group library-curators -> curator
  ```

  Mappings are applied at **every login**: a mapped role holds while the group does, and goes when
  the person leaves the group at the provider. Between logins nothing changes. Mappings never touch
  roles given by hand.

### 3.4 Disabling a login

*Disable…* on an Identity instance first says how many people log in through it. Once disabled, it
leaves the login page; its people keep their records but cannot log in this way, and the roles it
mapped stay until their next login elsewhere.

The **last enabled login cannot be disabled or deleted**, so nobody is locked out. Enable another
first.

---

## 4. Plugins

Everything VERA asks of the outside world is a plugin: reading the catalog, checking Kramerius,
logging in, sending mail, placing proposals, suggesting categories, drafting lists.

### 4.1 Kinds, implementations and instances

- A **kind** is the job (for example *Catalog adapter*).
- An **implementation** is the code that does it, in versions (for example *AlephOaiCatalogAdapter*).
- An **instance** is one configured use of an implementation (for example *MZK Aleph MZK01*), with
  its configuration, secrets, triggers and VERA's own settings. Several instances of one
  implementation can run side by side, one per catalog base.

Nothing runs until an instance exists and is enabled.

| Kind | Its job | Shipped implementation |
|---|---|---|
| *Identity* | a way to log in | *LocalAccounts*, *OidcIdentity* |
| *Input* | a way of entering items in the propose dialog | *EntryLink* (link from a portal) |
| *Identifier* | one identifier type | — |
| *Harvester* | finds new documents and proposes them | — |
| *Catalog adapter* | reads catalog records: page counts, material type, units | *AlephOaiCatalogAdapter* |
| *Property source* | supplies a value the catalog lacks | *ShelfMarkToSize* |
| *Registry* | says whether a digitized copy already exists | *KrameriusRegistry*, *RDCZ* |
| *Validation* | checks a record is complete enough to digitize | *MarcComparator* |
| *Restriction* | forbids digitizing (copyright, embargo) | *JqRestriction* |
| *Custody* | places proposals into request custodies | *JqCustody* |
| *Classifier* | suggests the category a proposal is approved into | *MaterialType* |
| *List generator* | drafts a digitization list for an intention | *PriorityThenMix* |
| *Link* | turns a pasted PID or viewer address into the canonical link | *KrameriusLink* |
| *Publication detector* | finds where a digitized item was published | *KrameriusPublicationDetector* |
| *Message* | where *Message…* hands a conversation to | *MailtoMessage* |
| *Delivery channel* | where hooks send: email, chat, webhook, file | *SmtpMailer* |
| *Export profile* | a named set of export fields and format options | *CsvExport*, *XlsxExport* |

Kinds marked "—" have no implementation among the shipped plugins.

An instance runs on **triggers**: *on proposal*, *on ingest*, *on record change*, *on schedule*,
*on demand*, *on login*, *on event*. A new instance gets every trigger its version accepts except
the schedule, which you add on *Schedules*.

### 4.2 The Plugins page

*Plugins* lists the implementations by kind, in the order a document meets them, each with its
instances. Filters: *Type*, *State* (*Enabled*, *Disabled*). Selecting an implementation opens its
drawer (installed versions, contract, signer, what it declares); selecting an instance opens the
instance drawer: configuration (secrets shown only as set), *When it runs*, schedules, *Recent
runs*, and the instance's actions.

![The Plugins page with an instance drawer open](images/plugins-page.png)
*Plugins: implementations grouped by kind; the drawer of an Aleph instance with its mirror state.*

### 4.3 Creating and configuring an instance

1. On *Plugins*, find the implementation and choose *New instance…*.
2. Fill *Name* (in both languages); it is what the instance's runs are listed under.
3. Fill the *Configuration* fields. Required ones are marked; optional ones say *optional*. Help
   text under each field gives an example.
4. Depending on the kind, fill VERA's settings:
   - *Catalog bases* (Property source, Validation, Restriction, Classifier, Custody): the bases
     the instance applies to, separated by spaces (`MZK01 MZK03`). Empty reads every record. With
     bases set, VERA does not call the instance for records of other bases, so an expression
     written for one base's cataloguing is not applied to another's;
   - *Request limit*: how often it may call the outside system; empty keeps VERA's default of
     300 requests per 5 minutes;
   - *Order* (Identity, Message, Classifier): the order on the login page, in the *Message…*
     dialog, or among classifiers (the first suggestion wins);
   - *Tiers of what it supplies* (Property source, Catalog adapter): the priority of its values; the
     highest tier with a value wins, and a hand-entered value (tier 100) outranks every plugin;
   - *Counts as an existing copy* (Registry): which registry states count as a digitized copy;
   - *Places into* (Custody): the request custody it places into;
   - *Offered on* (Export profile): the pages whose *Export…* menu offers it;
   - the login settings (Identity), see [3](#3-logins).
5. Choose *Create instance*. The new instance is enabled and runs from its next trigger.

To change an instance, open it and choose *Edit configuration…*, then *Save*. A change applies from
the instance's next run.

**Secrets** (passwords, client secrets) are never sent back to the browser. On a later edit the
field shows *••• set: leave blank to keep it*; leave it blank to keep the stored value.

The editor offers each field by its kind: a yes/no switch, a choice of fixed values (TLS on
*SmtpMailer*), a choice of instance (*Mail channel*), a table (an export's *Columns*, mapping
tables) with a picker of export fields, and for a jq expression the list of request and document
fields it can read. *JqCustody* also has *Try*: enter a *Document id to try* and VERA says whether
the rule would place the request (*Matches: the request would go into …*) or *Does not match*.

On a catalog adapter, *Re-read the mirror…* rereads source records into the mirror in batches; it can also run while the catalog is unavailable. The mirror retains the original source record. A live catalog read also refreshes the mirror.

VERA checks the configuration **on save** and refuses when a required field is empty (the message
names its label), a value is invalid (a number, a choice, a jq expression), the name is already
used by another instance of the same implementation, or the implementation allows no more
instances.

### 4.4 Enabling, disabling, deleting

- *Disable…* first lists what stops, by kind. For example: a catalog adapter can no longer be
  searched when proposing; a Custody rule's proposals are placed again; the last classifier removes
  the category suggestion; the last *Message* instance removes *Message…* everywhere; a delivery
  channel stops its hooks, whose deliveries wait until it is enabled again. The instance keeps its
  configuration and history, and its schedules are skipped, not deleted.
- *Enable* turns it back on. An instance whose version was built for another contract cannot be
  enabled (VERA 1.0.0 runs contract 1.x).
- *Delete…* stops the instance for good. Its runs stay on *Tasks* until retention removes them, and
  what it wrote stays in each record's history; its schedules are deleted. To stop it for a while,
  disable it instead.

The last enabled login can be neither disabled nor deleted.

### 4.5 Running an instance and resetting a mirror

- *Run now* starts a run at once, if the instance is enabled and accepts *on demand*. Follow it on
  *Tasks*. Instances that run only while somebody uses them (inputs, list generators, messages)
  cannot be run this way.
- *Reset…* (catalog adapters) clears the instance's cursors, so the next run reads the catalog from
  the start and rebuilds the mirror. Nothing in VERA's documents changes. Use it when the mirror is
  suspect or the catalog was reloaded.

### 4.6 New plugin versions and signed packages

A plugin comes as a signed `.jar` package.

**Installing a new implementation**
1. On *Plugins* choose *Upload plugin code…*.
2. Choose the package and *Read it*. VERA reads its descriptor before installing anything and shows
   its kind, what it supplies and what it is *Configured with*.
3. Choose *Install*. Nothing runs until you create an instance.

**Installing a new version of an implementation**
1. Open the implementation's drawer and choose *Upload a new version…*.
2. *Read it*: VERA compares the new version with the one in use: rules, properties and fields it
   adds or retires.
3. Choose *Install v…*. **No instance moves with it.**
4. For each instance, open it and choose *Move to v…*. VERA lists what changes first (*Adds the
   field …*, *Drops the field … and the value it had*, *Retires …*). Choose *Move*. The instance
   runs the new version from its next run.

Retiring a validation rule matters: defects under that rule are no longer reported, so approvals
made against it cover nothing. Read the list before moving.

**Signatures and trust.** VERA installs only packages in which every entry is signed by one
**trusted** signer. The images trust the certificate of the key that signed the shipped plugins
(MZK's). Further signers are added at deployment (`VERA_PLUGIN_TRUSTED_CERTIFICATES`, Helm
`trustedCertificates`), not in the application: see [INSTALLATION.md, Plugin signing](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#plugin-signing). An
implementation's drawer shows *signed by …*. The repository's test key is refused unless the
deployment explicitly allows it, which is only for trying VERA out.

Upload is refused when the file is not a `.jar`, has no VERA plugin descriptor, belongs to another
plugin, is a version already installed, or is not signed by a trusted signer.

### 4.7 The shipped plugins and their configuration

Field labels are as the instance editor shows them. *Secret* fields are never shown after saving.

#### AlephOaiCatalogAdapter — Catalog adapter

Reads records from an Aleph base over OAI-PMH and keeps a **mirror** that VERA searches. Supplies
page count, material type, shelf mark, title and unit; resolves NBN, ISSN, ISBN and shelf marks;
reads links pasted from the catalog. Triggers: on proposal, on ingest, on schedule, on demand.
One instance per base.

The **page count** is read from `300 $a` as it is catalogued: `245 s.`, `245 stran`, `[16] s.`
(unnumbered) as the number given; leaves (`24 l.`, `24 list.`, `24 listů`) and maps (`1 mapa`) as
two pages per leaf; a range `s. 51-58` as 8; parts add up (`114 s., [8] s. obr. příl.` = 122;
`XII, 245 s.` = 257). Whatever follows `:` or `;` (illustrations, size) is not counted. Volumes
(`3 sv.`) and unpaginated items get no page count; a curator enters it on *Validations*.

**Search** in the mirror (the propose dialog) needs at least 3 characters and returns at most 50
results, an exact record ID always first.

| Field | Required | Meaning |
|---|---|---|
| *OAI-PMH endpoint URL* | yes | for example `https://aleph.library.example/OAI` |
| *Catalog base* | yes | the identifier prefix, for example `MZK01` |
| *OAI set* | no | the set to mirror; for MZK `MZK01-VDK` |
| *Public catalog URL* | no | the record viewer base, to resolve links people paste from the catalog |
| *Request timeout* | no | for example `30s` |

See [5.1](#51-the-catalog) for the mirror schedule.

#### KrameriusRegistry — Registry

Checks whether a document is digitized in a Kramerius already. Triggers: on proposal, on ingest,
on schedule. One instance per Kramerius.

| Field | Required | Meaning |
|---|---|---|
| *API URL* | yes | the Kramerius API |
| *Viewer URL* | yes | the public viewer, for links |
| *Request timeout* | no | for example `30s` |

Its *Registry mapping* says which reported states count as an existing copy: by default
*published* counts, *(absent)* does not. A copy blocks nothing; it is information for whoever
decides.

#### RDCZ — Registry

Searches the Czech Register of Digitization for an existing digitized copy. It runs on proposal,
ingest and schedule. The registry result is named by its instance; states are mapped from the
states the registry returns.

#### MarcComparator — Validation

A client of the separate MARC comparator application, which compares records with other catalogs
(SKC, ČNB). Declares the rules *Poor match with another catalog* and *Kramerius links are valid*.
Triggers: on ingest, on schedule, on demand.

| Field | Required | Meaning |
|---|---|---|
| *API URL* | yes | the comparator service |
| *Account email* | yes | the service account |
| *Account password* | yes, secret | |
| *Catalog base mapping* | no | service codes to catalog bases, for example `MZK01=BOA001` |
| *Poor match threshold* | no | scores below it are poor matches, for example `0.7` |
| *Wait between requests* | no | for example `1s` |
| *Poll interval* | no | for example `5s` |

#### JqRestriction — Restriction

A jq rule over a document can forbid digitization. When the condition returns `true`, VERA shows
text to askers and an internal reason to curators. One example is a record marked “nelze digi”.

#### JqCustody — Custody

One instance is one rule: a jq condition over the proposal, and the request custody it places
matching proposals into (*Places into*, picked from the custodies on *User management*). Triggers:
on proposal, on record change. Try the rule on a real document with *Try* (see
[4.3](#43-creating-and-configuring-an-instance)).

| Field | Required | Meaning |
|---|---|---|
| *Placement expression* | yes | a jq expression; the proposal matches when it returns `true` |

The expression reads `.request` (`projectName`, `reason`, `batchId`, `requesterId`, …) and
`.document` (`catalogId`, `title`, `type`, `shelfMark`, `unit`, `properties`, `registryRecords`,
…). Examples:

```
.request.projectName == "Kramerius for schools"
.document.type == "periodical"
.document.catalogId | startswith("MZK03")
```

Use *Catalog bases* to limit a rule to the bases it was written for.

#### KrameriusLink — Link

Turns a Kramerius viewer page address or identifier into its canonical link. Its setting is
*Kramerius viewer address*.

#### KrameriusPublicationDetector — Publication detector

On a scheduled run, looks for published documents in Kramerius and sets their link. Its settings
are *API URL*, *Viewer URL* and optional *Request timeout*.

#### MaterialType — Classifier

Suggests a category from the document's material type. Trigger: on proposal.

| Field | Required | Meaning |
|---|---|---|
| *Mapping table* | yes | rows of *Material type* → *Category* (a leaf picked from the tree); VERA offers the types documents already have, such as `BK` |

Create categories first. With several classifiers, *Order* decides; the first suggestion wins.

#### ShelfMarkToSize — Property source

Fills the `size` property from the shelf mark. Define the `size` property on *Properties* first, as
*One of a set of values* (for example `A5, A4, A3, A2, folio`). Triggers: on ingest, on record
change, on schedule.

| Field | Required | Meaning |
|---|---|---|
| *Mapping table* | no | `prefix -> size` entries separated by commas, for example `II -> A3, III -> A4`; the longest matching prefix wins |
| *Property tier* | no | the tier of its values, default 50 |

#### PriorityThenMix — List generator

Fills a digitization list for an intention: by priority, then by the age of the request, within
the intention's category mix. One instance is enough. Trigger: on demand (the *Generate* button on
*Digitization Lists*).

| Field | Required | Meaning |
|---|---|---|
| *Overfill* | no | how many pages over a share's goal weigh as much as one page short: `1` takes whatever comes closest, `0` never goes over, `100` fills up rather than stop short |

If no list generator is enabled, the *Generate* button disappears.

#### SmtpMailer — Delivery channel

Sends email: verification and password mails, hooks, watchlist mail. The shipped instance is
*Mail server*, disabled until configured. Trigger: on event.

| Field | Required | Meaning |
|---|---|---|
| *SMTP host* | yes | for example `mail.library.example` |
| *SMTP port* | no | default `587` |
| *Sender address* | yes | the *From* address |
| *Use TLS* | no | a choice: `starttls` (default, port 587), `tls` (port 465) or `none` |
| *SMTP username* | no | when the server asks for a login |
| *Account password* | no, secret | |
| *Request timeout* | no | default `30s` |
| *Reply-to address* | no | |

1. Open *Mail server*, *Edit configuration…*, fill the fields, *Save*.
2. *Enable*.
3. Test it: create a hook with *Test…* (see [7](#7-hooks-and-notifications)), or use *Forgot your
   password?* on a local account with an email.

The instance drawer lists the hooks that send through it. *SmtpMailer* takes files: a hook with an
export profile attached sends the export as an attachment (see [7.2](#72-creating-a-hook)).

#### MailtoMessage — Message

*Message…* on a record opens the person's own mail program with a prepared message to the askers,
the manager or the list author. VERA keeps nothing of the conversation. The shipped instance is
*Mail*, disabled. Trigger: on demand.

| Field | Required | Meaning |
|---|---|---|
| *Copy sender* | yes | a switch; on copies the writer |

Enable it to make *Message…* appear.

#### EntryLink — Input

Lets an outside portal (such as the online catalog) link into VERA to propose a document. One
instance per portal.

| Field | Required | Meaning |
|---|---|---|
| *Allowed origins* | yes | one origin per line, for example `https://portal.library.example` |
| *Record parameter* | no | the portal's query parameter, for example `recordId` |

#### CsvExport, XlsxExport — Export profile

An export profile is a named set of fields offered under *Export…*. Shipped: *For scanning* (CSV,
offered on *Digitization Lists*: shelf mark, barcode, title, volume, pages, sorted by
shelf mark) and
*Overview* (XLSX: title, category, priority, project, status, pages, list). Trigger: on demand.

| Field | Required | Meaning |
|---|---|---|
| *Columns* | yes | a table: on each row a *Field* (picked from the export fields, such as `document.title`) and an optional *Heading* |
| *Sort by* | no | the export field the rows are sorted by, such as `iteration.shelfMark` |

*Offered on* chooses the pages: *Documents*, *Requests*, *Validations*, *Tasks*,
*Digitization Lists*. A scanning export belongs on *Digitization Lists*, so curators build a list
first. The number of rows is capped by the person's *Rows per export* limit.

---

## 5. Catalog, categories and properties

### 5.1 The catalog

VERA reads documents from the library catalog through a Catalog adapter. The adapter has no search
of its own: VERA searches a **mirror** of the catalog that a schedule keeps up to date.

1. Create one *AlephOaiCatalogAdapter* instance per Aleph base (see [4.7](#alephoaicatalogadapter-catalog-adapter)).
2. On *Schedules*, choose *New schedule*: the instance, a name such as *MZK01 — catalog mirror*,
   every 1 hour, and *If the previous run is still going*: *Skip this run*.
3. Watch the first run on *Tasks*. It reads the whole set; later runs read only what changed. Until
   it finishes, search finds only what has been read so far, which is worth telling everyone with
   a [system announcement](#75-system-announcement).

**How long it takes and how much room it needs.** Aleph sets the pace, not VERA: OAI-PMH hands out
records one page after another. On MZK's test, MZK01 (about 1.7 million records) loaded at 40–50
records a second, **about 10 hours**; MZK03 follows. The mirror takes about 2.3 kB of database per
record, **about 4 GB** for MZK01; size the database's storage for it. Later hourly runs take
minutes.

The instance drawer shows *Mirror: N records, synced …* or *Mirror: not synced yet*.

An MZK installation seed can add catalog instances with paused schedules. The pause reason is
shown on the schedule row; check whether the first run has finished before resuming a schedule.

Another library system needs its own catalog adapter plugin; the plugin API in the repository
([plugin API](https://github.com/moravianlibrary/vera/blob/main/docs/reference/integrations/plugin-api.md)) describes how to write one.

### 5.2 Categories

Categories are the lines of work: the tree all approved work is sorted into, and what mixes and
plans divide.

- *+ Top-level category* creates one at the top level; *+ Child category* creates one under the
  selected category.
- Documents sit only on **leaves**. A leaf that holds documents cannot take a child; use *Refine…*,
  which creates a child and moves the documents into it.
- *Edit…* renames or moves a category, with everything under it. A moved category starts with no
  share in any mix; where it was, its share becomes unallocated.
- *Delete…* removes an empty leaf with no intention scoped to it.
- *Grant custody…* gives category custody (see [2.6](#26-category-custody)).

Category names are kept in both languages. Category ids, needed in some plugin configuration, are
those of the categories you pick in the *MaterialType* table.

### 5.3 Properties

*Properties* lists the facts kept about documents and attempts. Page count, material type, shelf
mark and title are **predefined**: they can be edited but never deleted. Catalog facts are repaired
in the catalog and read again with *Recheck*; they are never entered by hand (the page count is the
exception).

To define a property:
1. *Properties* → *New property…*.
2. Fill:

   | Field | Meaning |
   |---|---|
   | *Key* | lower-case letters, digits and `_`, starting with a letter; never changes and is never reused |
   | *Name in English*, *Name in Czech* | |
   | *About* | *The document* (true whatever attempt is made, such as its size) or *One attempt* (such as the scanner used) |
   | *Type* | *Text*, *Number* (with a *Unit*), *Yes / no*, *Date*, or *One of a set of values* (with *Values* in both languages) |
   | *A list* | a record may hold several values |
   | *Visibility* | *Public* (read wherever its record is, *My Documents* included) or *Staff* |
   | *May be entered by hand* | and the *Tier of a hand value* |

3. *Create property*. VERA creates the permission `property.<key>.edit`.
4. On *User management*, add that permission to the roles of the people who will enter it.

Deleting a property removes its values, its permission from every role, and any watchlist or
intention condition on it; VERA lists these first. Its key is never used again.

---

## 6. Validations and their rules

Before a document goes to scanning, VERA checks it. The checks are plugins:

| Kind | What it does | Shipped |
|---|---|---|
| *Validation* | finds **defects**: a record not complete enough to digitize. Curators accept (*approve*) or deny them on *Validations*. | *MarcComparator* |
| *Restriction* | **forbids** digitizing when a rule matches. Only an administrator can overrule it. | *JqRestriction* |
| *Registry* | reports an existing digitized copy; blocks nothing | *KrameriusRegistry*, *RDCZ* |

Validation and restriction plugins find; they never fix. A defect points to the catalog record,
which is repaired in the catalog and read again with *Recheck* on the document.

As administrator you:
- **configure the instances** (see [4.7](#marccomparator-validation)), and limit each to the
  *Catalog bases* its rules were written for;
- **read the rules** an implementation declares in its drawer, under *Rules*. A rule's code stays
  the same between versions, so approvals made against it stay valid;
- **schedule rechecks**: a *Validation* or *Registry* instance on a schedule rechecks the documents
  still in play (with an open request or an iteration not yet published);
- **move instances to new versions** carefully: a retired rule's defects are no longer reported and
  the approvals made against it cover nothing (see [4.6](#46-new-plugin-versions-and-signed-packages));
- **overrule a restriction** when it is wrong for a document: on *Documents*, open the document,
  *More* → *Overrule restriction…*, give the reason, *Overrule*. A recheck that no longer finds the
  restriction clears it by itself.

Disabling a validation stops its rules on ingest; defects it already found stay. Disabling a
restriction stops new prohibitions; what it already forbade stays forbidden until a recheck clears
it or you overrule it.

---

## 7. Hooks and notifications

### 7.1 What a hook is

A **hook** sends a message to a fixed destination when something happens in VERA: it subscribes to
one or more **events**, optionally narrowed by a condition, and sends through one **delivery
channel** (a *Delivery channel* plugin instance; in 1.0.0 *SmtpMailer*, email) to a recipient,
with its own batching and retries.

Events you can subscribe to:

| Group | Events |
|---|---|
| *Requests* | `request.created`, `request.approved`, `request.declined`, `request.held` |
| *Documents* | `iteration.ingested`, `iteration.ingest_failed`, `iteration.verdict_accepted`, `iteration.verdict_denied`, `iteration.verdict_revoked`, `iteration.restricted`, `iteration.reclassified`, `iteration.cancelled`, `iteration.not_digitizable`, `iteration.listed`, `iteration.digitized`, `iteration.published`, `iteration.link_added`, `iteration.link_changed`, `iteration.link_made_primary`, `iteration.link_removed` |
| *Records* | `document.relinked`, `document.property_changed`, `iteration.property_changed`, `document.registry_changed` |
| *Lists* | `list.created`, `list.dates_moved`, `list.started_early`, `list.started`, `list.marked_done`, `list.deleted` |
| *Tasks* | `run.finished`, `run.failed` |

Configuration changes made by administrators are not hook events; they go to the audit trail
(see [9](#9-audit-trail-and-observability)).

### 7.2 Creating a hook

You need an enabled delivery channel first (*Mail server*).

1. *Hooks* → *New hook…*.
2. *Name*.
3. *When*: pick the events.
4. *Only when* (optional): a condition with the filter chips of the page that lists the event's
   subject, for example *category under Periodicals* for document events.
5. *Send through*: the delivery channel. When the channel takes files (*SmtpMailer* does), you can
   *Attach an export profile*: the hook then attaches the export of the event's subject, for
   example on `list.started` the *For scanning* CSV with every document of the list.
6. *Email address or recipient*: the fixed address the hook sends to, such as a team mailbox.
   Alternatively, tick *Recipient is a VERA user who can turn this email off* (*Recipient
   preference*, email channels only): the hook then mails the person who asked for the request the
   event concerns, and you fill *Name in user preferences* (such as *Tell me when my request is
   decided*) and *Enabled by default for recipients*. Each recipient can switch the hook off in
   their preferences. For request events it mails that request's asker, for document events
   everyone who asked for the document; each gets their own email in their language.
7. *Message*: the text, with public placeholders such as `{title}`, `{decision}`, `{public_text}`
   and `{link}`.
8. *Timing*: *Send each event at once*, or *Wait for more* with *Quiet wait · min*, *Maximum wait ·
   min* and *Combine by* (*recipient* or *all events*).
9. *If delivery fails*: *Attempts* (1–10) and *Wait between attempts*: *Fixed · 5 min* or
   *Growing · 1, 2, 4… min*.
10. *Preview and send a test…* shows the *Public preview* and *Send test* sends a sample; a test
    does not save the hook or add delivery history.
11. *Create hook*.

![The hook editor with events, recipient, message and retries](images/hook-editor.png)
*The hook editor: events, condition, channel, recipient preference, timing and retries.*

A hook sends public wording only: internal reasons and channel secrets are not included.

**The message's data.** Every delivery carries a JSON document (`schema: vera.hook/1`) with its
events; a webhook or a file receives it whole, an email fills its template from it. For a list
event it holds the list and **every document on it** (catalog ID, unit, title, type, shelf mark,
identifiers, pages, properties, category, priority, project), so the receiver need not call VERA
back. See [the hook description in the repository](https://github.com/moravianlibrary/vera/blob/main/docs/reference/integrations/hooks.md).

**Delivery channels.** VERA 1.0.0 ships one channel, *SmtpMailer* (email, attachments included).
The *Delivery channel* plugin kind is ready for a webhook too (VERA then requires an `https://`
address), SFTP, a shared folder or chat; such a channel is its own plugin on the plugin API
([plugin API](https://github.com/moravianlibrary/vera/blob/main/docs/reference/integrations/plugin-api.md)). How this connects VERA to a digitization line is
described in *VERA in a digitization line*.

### 7.3 Looking after hooks

*Hooks* lists every hook with *Fires on*, the channel and the state; filter by *Channel* and *State*
(*Active*, *Paused*, *Needs attention*). A hook's detail shows its subscription, recipient, timing,
retries, a public preview and *Deliveries* with the attempts of the last 7 days.

| Situation | What to do |
|---|---|
| a delivery **gave up** (ran out of attempts) | fix the cause (the endpoint, the mail server), then *Retry* or *Retry all*; or *Discard…* it |
| deliveries are **waiting** for a batch | *Send now* sends them at once |
| a hook is noisy or wrong | *Pause…* with a reason; events while paused are never sent later. *Resume* starts with the next event |
| a hook is no longer wanted | *Delete…*; its delivery history stays for the retention period |
| the channel is disabled | the deliveries wait; they resume when the channel is enabled again |

Delivery history is kept for 30 days. A delivery that gave up stays until it is retried or
discarded.

### 7.4 Notification settings

What people receive is partly theirs to choose:
- **Hook emails**: in *Preferences → Notifications* each person switches user-addressed hooks on or
  off, or all at once (*No Hook email*); *Do not send notifications* suppresses everything. Every
  hook email carries a link to these choices.
- **Watchlists**: people save filters as watchlists and choose, per watchlist, whether they are told
  by browser push or by a delivery channel. As administrator you manage **system watchlists** on
  *System watchlists*: shared filters and their audience, created from a page's filter bar.
- **Browser push** works only if the deployment has VAPID keys ([INSTALLATION.md, Secrets](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#secrets)).
  Anyone checks it on *Preferences → Watchlists* with *Send a test notification*. When the VAPID
  keys change, the browser registers again the next time VERA is opened.
- **Finished tasks**: the system watchlist *My finished tasks* tells everyone when a task they
  started (an export, say) ends, and the notification offers its file for download. *Failed in the
  last 7 days* and *Finished, started by hand* are for administrators.

### 7.5 System announcement

*System announcement* (a sidebar entry; the permission `announcement.manage`, which the *Admin*
role has) is one announcement for everyone: a strip above every page and on the login page. Use it
for a planned outage, a fault, or while the catalog is still loading.

1. Open *System announcement*.
2. Fill *Announcement text* in Czech and add English; when only one language is filled, everyone
   sees that one.
3. Choose its *Severity*: *Information*, *Warning* or *Outage*.
4. Optionally *Show until* (date and time); after it the announcement goes by itself. Empty: until
   removed.
5. *Publish*. The page shows how it looks; others see it within a few minutes.

Publishing again replaces the announcement; *Remove* ends it at once. People cannot close it.
Publishing and removing are recorded in the audit trail.

---

## 8. Tasks and schedules

### 8.1 Tasks

*Tasks* lists every background run: catalog mirrors, rechecks, generated lists, ingests, custody
placement, plugin runs. *Running* runs are at the top, *Finished* below; filter by *State*,
*Trigger*, *Plugin*, *Started by* (*Me* included) and *Started*. People without `task.read` see only their own runs
under *My Tasks*.

A run opens in a drawer: *Plugin*, *Trigger*, *Started*, *Took*, *Items* with *Errors*, *What it
changed*, the *Log* (*Download log*) and *Result files*.

| Action | When |
|---|---|
| *Cancel…* | a running run; it stops after the current item, and what it changed stays |
| *Run again* | a failed or cancelled plugin run; a new run, linked to the old one |

Run states: *Running*, *Done*, *Done with errors*, *Failed*, *Cancelled*, *Skipped*.

**Retention.** Runs are kept 90 days, failed and cancelled ones 365 days by default. To change it,
choose *Change…* under the list (*Keep runs for*: *Runs, days* and *Failed and cancelled, days*);
failed runs must be kept at least as long as the others. Nobody deletes runs by hand. When a run
expires, what it changed stays in each record's history; only the account of the run goes.

### 8.2 Schedules

A schedule is set on *Schedules* and only there; an instance's drawer shows its schedules and
links back. Intention repeats are listed here too, but are edited on *Intentions*.

1. *Schedules* → *New schedule*.
2. *Plugin instance*: the instance it runs (only instances that accept *on schedule*).
3. *Name*, in both languages.
4. *Repeat*: *Every N minutes*, *Every N hours*, *Daily*, *Weekly*, *Monthly*, with the time. Every
   5 minutes is the shortest; anything faster is an event, and events are hooks.
5. *If the previous run is still going*: *Skip this run* (the next one catches up; right for
   refreshes such as a mirror) or *Wait, then run* (never misses one; right for sweeps).
6. *Next runs* previews the times. *Create schedule*.

On a schedule's row, *Last run* shows the latest run. *Run now* starts a run by hand and shows it
as the latest run; the schedule is unchanged;
- *Pause…* with a reason (*Why*), shown on the schedule so nobody resumes it too early; a run in
  progress finishes. *Resume* lets it run by itself again;
- *Edit*, and in the editor *Delete schedule…*; the instance can still be run by hand, and its
  runs stay.

The timeline at the top shows the next 24 hours, 7 days or month: one dot per run.

![Schedules with a paused mirror schedule and its reason](images/schedules.png)
*Schedules: the timeline and a paused schedule with who paused it and why.*

---

## 9. Audit trail and observability

VERA has no audit page of its own. Every change an administrator makes (roles, users, groups,
custodies, plugin instances, schedules, hooks…) is recorded in the **audit trail** with who made
it, when, and what changed field by field (a plugin secret only as *changed*, never its value).
The audit trail is kept for ever.

The audit trail, VERA's logs, traces and the browser's errors are read in **HyperDX**, which the
deployment runs when observability is on. Its sources:

| Source | What it holds |
|---|---|
| *Audit* | every configuration change and every event of the event catalogue; kept for ever |
| *Access* | every request through the web server: method, route (the template, never the filled path), status, duration, size; not sampled |
| *Logs* | the application's and the workers' logs |
| *Traces* | traces of requests, jobs and plugin calls; **10 %** kept by default (`observability.traceSampleRatio`), the browser's errors, page views and acts always |
| *Client usage* | page views and acts chosen, for an overview of use |
| *Metrics*, *Sessions* | metrics and browser sessions | VERA ships three dashboards for the audit trail (access
changes, plugin instances, projects with their requests) that are imported into HyperDX. Setting
up HyperDX, its first user and its ingestion key is a deployment task: see [INSTALLATION.md, chapter 10](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#10-observability).

Useful for you:
- when a page shows *Something went wrong*, *Copy details* gives a *Reference*; searching for it in
  HyperDX finds the error and the request behind it;
- the *Audit* source answers "who changed this role" or "who disabled this instance";
- people are recorded only by user id, and readers not at all; names, emails, reasons and message
  texts are never recorded.

---

## 10. Troubleshooting

| Symptom | Likely cause | What to do |
|---|---|---|
| A person sees *No access yet* | they hold no role: their login's default role is none, or a mapping did not match | *User management* → *Users*, select them, *Roles…*; or set a default role on *Ways in* |
| A person sees *You cannot open …* | their roles do not include the page | check their roles; compare with [the grants table](#what-each-shipped-role-grants) |
| Login refused: *This account is suspended* | the person is suspended | *Restore* on their record |
| Login refused: *The login was cancelled or refused at the provider* | client, secret or redirect URI wrong at the provider, or the person refused | check the provider's client and the redirect URI `<VERA address>/api/login/<instance id>/callback` |
| A person logs in as a second, new user | first login through another provider without *Match by email*, or the user id claim changed at the provider | *Link identity…* on the original record for future logins; consider *Match by email* |
| A role from the provider does not appear | mappings apply only at login; the group name or *Groups claim* is wrong | check *Claims it maps to roles* and *Groups claim*; ask the person to log in again |
| A role cannot be saved | a permission misses one it needs, or nobody could manage access | follow the editor's message: grant the needed permission, or keep `access.manage` |
| A login cannot be disabled | it is the last enabled login | enable another first |
| No verification or password mail | *Mail server* disabled or misconfigured; *Local accounts* names another *Mail channel* | check and enable *Mail server*; check *Tasks* for failed mail runs |
| An admin-created local account cannot log in | no password set yet, or its link expired after an hour | the person uses *Forgot your password?* (needs an email on the account) |
| Searching the catalog finds nothing or little | the mirror is not synced: schedule paused, first run still going, or failed | *Schedules*: resume; *Tasks*: follow or *Run again*; the instance drawer shows the mirror state; during the first load, publish a *System announcement* |
| Catalog search searches nothing | the text has fewer than 3 characters | type at least 3 characters |
| Browser notifications do not arrive | the browser or the system blocks them, or the deployment has no VAPID keys | *Preferences → Watchlists* → *Send a test notification*; its message says where it fails |
| The mirror looks wrong after catalog changes | stale cursors | *Reset…* on the catalog adapter, then *Run now* |
| A curator does not see a proposal | no Custody rule places it in their custody, or their role lacks `request.read`/`request.decide` *in custody* | check the custody's record and the rule's *Places into*; check the *Fallback* |
| Proposals pile up in the *Fallback* with nobody seeing them | the Fallback has no members | add members to the Fallback |
| A Custody rule shows a warning on *Plugins* | its custody was deleted | edit the rule and pick another custody |
| Failed additions (*Could not be added*) | the ingest failed for some items of a batch | *Documents* → *Group by batch* → *Retry failed* |
| A document is *forbidden* by a restriction that does not apply | the rule misreads the record | repair the catalog and *Recheck*, or *Overrule restriction…* |
| A hook delivery *gave up* | the channel or the endpoint failed | fix it, then *Retry* / *Retry all* on *Hooks* |
| Hook deliveries are *waiting* | the channel is disabled, or batching | enable the channel; *Send now* |
| A run failed | the outside system was unavailable, or the configuration is wrong | open the run, read the *Log*; fix; *Run again* |
| *Run now* is refused | the instance is disabled, or it does not run on demand | enable it; for registries use a schedule |
| An instance cannot be enabled | its version was built for another contract | upload a version built for contract 1.x |
| Plugin upload refused | not a `.jar`, no descriptor, version already installed, or an untrusted signer | check the package; trust a new signer at deployment |
| *Generate* or *Message…* has disappeared | the last list generator or Message instance is disabled | enable one |
| *Something went wrong* on a page | an error in the client | *Copy details*; find the *Reference* in HyperDX |

