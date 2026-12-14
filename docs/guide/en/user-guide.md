# VERA 1.0.0 — User guide

## What VERA is

VERA decides what will be digitized next, and
keeps track of why.

- **Readers, staff and projects propose** documents from the library catalog.
- **Curators decide** on the proposals and look after the approved work in their line.
- **Planners** (digitization curators) shape the work by category and turn it into
  **digitization lists** for the scanning room.
- VERA **follows each document** until it is published in Kramerius, and flags what stands in the
  way: problems in the catalog record, a rule that forbids digitizing, or a copy that already
  exists in a registry such as Kramerius or the Czech Register of Digitization (RDCZ).

VERA does not edit catalog records. When a record has a problem, VERA points you to the catalog,
and after the record is repaired there you ask VERA to read it again.

This guide is for people who use VERA day to day. Installing and administering VERA is covered by
the [administrator guide](admin-guide.md).

## Roles

What you see in VERA depends on your roles. An administrator gives them to you, or they come with
your login (for example, all library staff get the staff role). You can hold several roles; you
then have everything each of them gives. Your roles are listed in **Preferences → Account**.

| Role | Who it is for | What you can do | Sidebar entries |
|---|---|---|---|
| **Reader** (`reader`) | researchers and patrons | propose documents and follow your own requests; at most 10 items at once and 100 accepted items a day | My Documents |
| **Staff** (`staff`) | library staff | the same as a reader, with a daily limit of 300 | My Documents |
| **Project user** (`project-user`) | people running a funded project | start projects and run those you manage; follow the documents and intentions of your projects; limits as staff | My Documents, Projects, Intentions |
| **Curator** (`curator`) | curators of a collection or line of work | decide proposals in your request custody; validate, reclassify, put on hold and publish in your category custody; decide projects | My Documents, Documents, Requests, Validations, Projects, Categories, My Tasks |
| **Digitization curator** (`dig-curator`) | planners of the digitization | plan the work: digitization lists (up to 500 items each), intentions, category mixes, every project; in your custody, everything a curator does | as curator, plus Digitization Lists, Category mixes, Intentions |
| **Admin** (`admin`) | administrators | everything, everywhere; also overruling restrictions, users, plugins, hooks, the system announcement | all entries |

**Custody** means what you are responsible for:
- **request custody** decides which *proposals* you see and decide (for example *Periodicals*);
- **category custody** decides which *approved work* you look after (a category of the tree and
  everything below it).

A role says what you may do; custody says what you may do it to. Administrators set request
custodies; category custody is granted on the Categories page.

---

## 1. Logging in and out

![Login page](images/login-page.png)
*Screenshot: the page "Log in to VERA" with the ways to log in and the Language choice.*

1. Open VERA in your browser. You see **Log in to VERA** with local sign-in. An OIDC login appears after an administrator sets it up; other ways to log in
appear according to the enabled plugin instances.
2. If you want the other language, pick it under **Language** before you log in. VERA remembers
   the choice.
3. Choose your way to log in and follow it. With a local account, fill in **Username** and
   **Password** and press **Log in**.
4. After logging in you land on the first page in your sidebar (for most people, **My
   Documents**). If you were sent to log in from a link, you come back to that link.

When a **system announcement** is out (a planned outage, say), it shows as a strip above the login
form before you log in (see [System announcement](#system-announcement)).

**A local account.** A fresh installation has local accounts enabled and sign-up off. If an
administrator enables sign-up, the login form shows **No account yet?** and **Create an account**:
1. Fill in **Your name**, **Email**, **Username** and **Password**, and press **Create the
   account**.
2. Open the email VERA sends you and click the link within 24 hours. Your email is verified and
   you are logged in.
3. If the email does not come, use **Send the link again**.

**Forgotten password** (local accounts only): on the login form press **Forgot your password?**,
give your account's email and press **Send the link**. The link works for 1 hour. Setting a new
password logs you out everywhere else.

**No access yet.** If you see *No access yet*, an administrator has not yet given your account a
role. Ask the library to give you one.

**Logging out:** open the user menu at the foot of the sidebar (your name) and choose **Sign
out**.

## 2. Finding your way around

![The VERA shell](images/shell.png)
*Screenshot: the sidebar on the left with entries and a badge, a page with filter bar, list and
record pane on the right, and the user menu at the foot of the sidebar.*

### The sidebar

The sidebar lists the pages your roles let you open, always in the same order and without
groups. A page you cannot use is not shown at all. On a laptop you can collapse the sidebar to a
narrow rail of two-letter marks; hover it to open it for a moment.

The only number in the sidebar is a **badge**: how many of that page's watchlists have something
new for you (see [Watchlists and notifications](#14-watchlists-and-notifications)).

While a task of yours is running (for example an export), the foot of the sidebar shows **Tasks
running**; click a run to see its details and result.

### System announcement

When an administrator announces something to everyone (*The catalog is still loading, search does
not find everything yet*, or a planned outage), it shows as a strip above every page and on the
login page. Its colour and icon give its severity: **Information**, **Warning** or **Outage**. An
announcement with an end shows **Until …** and disappears by itself then. It cannot be closed: it
stays until it ends or the administrator removes it. A new announcement appears within a few
minutes without reloading the page.

### The user menu

At the foot of the sidebar, under your name:
- **Watchlists**, **Notifications**, **Display** and **Account** open the tabs of Preferences;
- **Appearance**: System, Light or Dark;
- **Sign out**.

### Lists, record panes and filters

Most pages are a list with a **record pane**: click a row and its details open beside the list
(on a phone, over it). Each record's actions are at the top of its pane; less common ones are
under **More**. You only see the actions you are allowed to do.

Above the list is the **filter bar**:
- a **search** field (on Documents it finds title, catalog ID, volume, shelf mark and NBN);
- a few filters right on the bar, such as **Status**;
- **Add filter** for the rest; date and number filters take a range;
- each filter value shows how many records it would find;
- **Clear all** removes the filters;
- some pages can **group** the list (for example **Group by batch**); grouping only changes how
  the list is shown;
- **Documents** and **Requests** can **sort** the list (**Sort the list**): Documents by **Most
  urgent**, **Newest request**, **Oldest request**, **Title**, **Shelf mark**; Requests **Oldest
  first** or **Newest first**;
- staff pages (Requests, Validations, My Tasks, a digitization list) have **Export…** on
  the bar, which exports what the filter shows; on Documents you export the selected rows (see
  [Export](#exporting-and-handing-a-list-to-the-scanning-room)).

The address in your browser always includes the filter, grouping and selected record, so you can
send a link that opens exactly what you see. The addresses `/documents/<id>`, `/requests/<id>`, `/lists/<id>` and
`/tasks/<id>` open their page with that document, request, list or task selected.

## 3. Proposing documents

Everyone who can propose does it the same way, from **My Documents** (or **Documents**) with
**Propose…**. People who may also decide proposals see **Add…** instead (see
[Proposing as a curator](#proposing-as-a-curator-add)).

![Propose dialog, step Items](images/propose-items.png)
*Screenshot: the Propose… dialog on the Items step, with the ways to add items as tabs and three
items checked in the list below.*

### Step 1: Items

A dialog’s explanation appears below its title. The dialog holds one list of items. You can fill it in any of these ways, and mix them:

| Way | What you do |
|---|---|
| **Identifier** | choose the **Identifier type** (catalog ID, ČNB/NBN, ISBN, ISSN, barcode, shelf mark), type the value, optionally the **Volume or issue** and **Why**, and press **Add**. If the value is not a known identifier, change **Identifier type** or enter a new identifier; the dialog switches the selected type to the newly recognised type. |
| **Catalog search** | type at least 3 characters of a title or record ID and add a result; or paste a record's link or ID (**Record link** when the catalog cannot be searched). At most 50 results show, an exact record ID always first; when there are more, VERA says *Showing the first 50 results — narrow the search* |
| **Paste list** | paste **Items, one per line**: `identifier ; volume or issue ; why`. Lines starting with `#` are skipped. Choose a type, or **Detect the type** |
| **File upload** | a CSV or TXT file with the same columns |
| **Barcode scan** | press **Start scanning** and scan one book after another with a barcode reader; each code is added as it arrives.  |

While searching, VERA shows **Searching the catalog…**; on failure it shows **The search failed.** and **Try again**. If no record is found, it shows the selected catalog name followed by **reads no record in that. Paste the address of the record’s page, or its ID.** and offers the **Record link or ID** field.

As each item lands, VERA looks it up in the catalog and tells you what submitting will do:

| What you see | Meaning |
|---|---|
| **New** | nobody's work on it is moving; it becomes a new proposal |
| **In VERA** | someone else already asked for it and the work is moving; your ask **joins** it and you follow that work |
| **Already yours** | you already asked for it; it will be skipped |
| **Which volume?** | the record has several volumes or issues; choose one (or remove the item) |
| **Which records?** | the identifier matches several catalog records; pick one or more |
| **Which type?** | a pasted line could be several identifier types; pick one |
| **Not in the catalog** / **Not a known identifier** | it cannot be proposed as typed |
| **Already available** | a digital copy already exists, with a link: you may be able to read it straight away |

Checks of registries and restrictions that do not answer in time show **Checked after you
submit**: VERA checks them after you send the proposal.

When the list is ready, press **Continue**.

### Step 2: Details

![Propose dialog, step Details](images/propose-details.png)
*Screenshot: the Details step with Batch name, Why and Project.*

- **Batch name** (optional, when you send several items): a name for this submission, so curators
  can see the items belong together.
- **Why**: your reason. It is optional; a reason given on an item wins over this one. Only you and
  the curator deciding read it.
- **Project** (optional): if you are a member of a project, you can propose into it. In a
  *proposed* project the items are approved together with the project; in an *approved* project
  each is decided on its own.

Press **Submit**.

### Step 3: Submitted

VERA reports what happened: how many items were proposed (*proposed — waiting for review*), how
many joined work already in VERA, and which were skipped. The submission gets a batch number
(**Submitted as B-…**). You can **Download skipped** to keep a list of what was not sent.

### Limits

| Role | Items at once | Accepted items per day |
|---|---|---|
| Reader | 10 | 100 |
| Staff, Project user | 10 | 300 |
| Curator, Digitization curator, Admin | no limit | no limit |

The dialog shows how many you have left today and warns you with **Approaching daily limit**.
When the limit is reached you see **Daily proposal limit reached**; you can propose again the next
day (the library's day, Prague time). If you add more items than you may send at once, the rest
are not added; submit these and then propose the rest.

### Proposing from a link

A link from another library service can open **Propose…** with one item already filled in. The
item is checked as usual, and nothing is sent until you press the submit button yourself. If you
are not logged in, you log in first and come back to the same link.

### Proposing as a curator: Add…

If you may decide proposals, the button is **Add…**, and the Details step offers **Approve now**:
- choose a **Category** (a category with no subcategories) and a **Priority**, the same for all
  or **Set for each item separately**;
- new items skip review: each is approved as soon as its checks answer, and goes to **Documents**;
- an item with an existing copy still waits in **Requests** like any other, because a rescan needs
  a reason.

## 4. Following your requests (My Documents)

![My Documents](images/my-documents.png)
*Screenshot: My Documents with the Status column showing Waiting for review, Scheduled and
Available, and one record open in the pane.*

**My Documents** lists everything you asked for. If you hold the project user role, it also lists
what other members asked for in your projects.

Each row shows a simple **status** that tells you whether to wait:

| Status | What it means |
|---|---|
| **Waiting for review** | a curator has not decided yet |
| **Not accepted** | the proposal was declined; open it to read why |
| **Withdrawn** | you withdrew it |
| **Being added** | it was approved and VERA is reading its record from the catalog |
| **Being checked** | VERA is checking the record, or something must be resolved first |
| **Not available** | a rule (for example copyright) does not allow it to be digitized |
| **On hold** | the work is stopped for now, or the item could not be digitized; open it to read why |
| **Waiting to be scheduled** | everything is in order; it waits to be put on a digitization list |
| **Scheduled** | it is on a digitization list |
| **Available** | it has been digitized; once a link is set, **Read it** opens it |

If somebody asked for the same document before you, your ask follows their work and shows its
status.

Open a row to see:
- **Status**, **Asked** and **Read it** (the link, once the scan can be read);
- **Why I asked** — your reason;
- the public **Properties** of the document;
- **What has happened** — the steps so far: accepted, not accepted, not available, on hold,
  digitized, available to read. Staff names and internal notes are never shown here.

Use the **Status** filter and the search (**Search my documents…**) to narrow the list. Above the
list is the ready-made watchlist **Available to read**: it shows each of your documents as soon as
you can read it, and can tell you about it (see [Watchlists](#14-watchlists-and-notifications)).
You can save more watchlists yourself.

### Withdrawing a request

While your request is still **Waiting for review**, you can withdraw it:
1. Open it and choose **Withdraw…**.
2. Confirm. (**Keep it** closes the dialog without withdrawing.)

Nobody reviews it any more. Other people's requests for the same document stand. Withdrawing is
final: if you ask again later, it is a new request.

## 5. The life of a document

This is the path a document takes, and who moves it:

1. **Proposed.** Someone proposes it. VERA checks the catalog record, existing copies and
   restriction rules. Rules set by the administrator place the proposal in one or more **request
   custodies**; the curators of those custodies see it on **Requests**.
2. **Decided.** A curator approves it into a category at a priority, or declines it. One decision
   covers everyone who asked. A proposal in a proposed project is decided with the project.
3. **Being added.** VERA reads the catalog record and runs the checks: validation rules on the
   record, restriction rules, registries.
4. **Validation.** If the checks find a defect (for example a missing page count), the item waits
   on **Validations** until a curator rules on it or the record is repaired.
5. **Ready.** When nothing stands in the way, the item is in the **pool** of items ready to be
   listed.
6. **On a list.** A planner puts it on a digitization list. It is **Planned** until the list's
   start date, then **In progress**.
7. **Digitized.** When the list is marked Done, its items are Digitized.
8. **Published.** A curator adds the link where the scan can be read (for example in
   Kramerius). The askers see **Available** and can read it.

Staff pages show a more detailed status. When several apply, the first one in this table is
shown:

| Status | Meaning |
|---|---|
| **Awaiting a decision** | a proposal; nobody has decided yet |
| **Being added** | approved; VERA is reading the record |
| **Declined**, **Withdrawn** | no work on it; the latest request was declined or withdrawn |
| **Cancelled** | put on hold by a curator |
| **Could not be digitized** | marked so on its list |
| **Digitized**, **Published** | scanned; published once it has a link |
| **Forbidden** | a restriction rule does not allow it |
| **Denied in review** | a curator ruled its record's defects substantial |
| **Review needed** | its record has defects nobody has ruled on yet |
| **Enqueued**, **Could not be added**, **Ready**, **Planned**, **In progress** | its progress |

A defect found after the scan does not move the progress back; it shows beside the status as
*review needed* or *denied in review*.

## 6. Documents: the approved work

*For curators, digitization curators and admins.*

![Documents page](images/documents.png)
*Screenshot: Documents with the Status, Decision and Progress filters, the list, and a record pane
with the cards Asked by, Existing copies, Defects and History.*

**Documents** shows approved work: every document with a digitization attempt, until it is
published or put on hold. Undecided and declined requests are on **Requests**.

**Filters** on the bar: **Status**, **Decision**, **Progress**. Under **Add filter**: Validation,
Forbidden, Cancelled, Category, Project, Priority, Existing copy, Asked by, Pages, Asked, and the
document properties. You can **Group by batch** or **Group by project**.

The record pane shows, in this order: **Asked by**; **Existing copies**; for the current attempt
its **Defects**, **Adding** (reading the record from the catalog), **Digitization** (its list, dates and links) and earlier
attempts; **Catalog record** (title, type, shelf mark and page count with where each comes from,
and **Open in the catalog**); **Properties**; **History**.

Two things are deliberately not done here:
- deciding a proposal — use **Decide in Requests**;
- ruling on a defect — use **Resolve in Validations**.

### Picking several documents

With **Select** you can tick rows, or **Pick all N** matching the filter. **Actions** then offers,
depending on your roles:
- **New list from these** and **Add to list** (digitization curators, see
  [Digitization lists](#13-digitization-lists));
- **Enter a property** (only for properties you may enter by hand);
- **Export…** (a file, see [Exporting](#exporting-and-handing-a-list-to-the-scanning-room)).

**Stop selecting** ends it.

## 7. Deciding proposals (Requests)

*For curators (in their request custody), digitization curators and admins.*

![Requests with the Decide card](images/requests-decide.png)
*Screenshot: Requests grouped by batch, one proposal open with the Decide card: Category with the
suggestion, Priority, and the Approve and Decline buttons.*

**Requests** lists the proposals within your reach: first those awaiting a decision, then the
declined and withdrawn. Each row names the request custodies it is in. An approved request moves
to **Documents**.

Useful filters: **Decision**, **Request custody**, Material type, Project, Existing copy, Asked by,
Batch, Askers, **After the project's approval**. Group by **batch** or **requester**.

### Approving

1. Open the proposal. The pane shows the **Decide** card, **Asked by**, **Placed in** (the
   custodies and why), **Existing copies**, the **Catalog record**, **Properties** and **History**.
2. Choose the **Category**. It must be a category with no subcategories. If VERA has a suggestion,
   it shows **Suggested**; press **Use it** to take it.
3. Choose the **Priority**: Urgent, High, Normal or Low.
4. Press **Approve**.

Everyone who asked for the document is approved at once, and the document moves to
**Documents**. You may approve into any category, even one outside your own category custody;
its curators then look after it.

**While checks are running** (*Checks still running*), the proposal cannot be approved yet: wait
until the checks answer. It can be declined at any time.

**An existing copy.** If a registry already has the document (for example *Kramerius already has
it*), approving means scanning it again. The button becomes **Approve as rescan** and you must
fill in **Why scan it again** (for example *the existing scan is 150 dpi greyscale*).

### Declining

1. Press **Decline**.
2. Fill in **What they are told**: about the document, never about anyone's motives. Every asker
   reads it.
3. Optionally add an **Internal note**, which only staff read.
4. Confirm.

A decision is final. If someone asks again later, it is a new request.

### Approving a whole batch

1. **Group by batch**.
2. On the batch's header press **Approve N…**.
3. Choose one category and priority **for all**; untick any item you want to decide on its own.
4. Press **Approve**.

Rescans and items still being checked are never approved in bulk; they are left out and counted,
and wait for you on Requests. There is no bulk decline: a decline carries a reason every asker
reads.

### Proposals from projects

- In a **proposed** project, proposals are marked *approving the project approves it too*. You can
  still decide one on its own before the project is decided.
- When a project is **approved**, its pending proposals stay on Requests marked **after the
  project's approval**, with the project's priority pre-filled. You only choose the category and
  approve.

### A proposal outside your custody

If you open a link to a proposal in another request custody, VERA says it is not within your reach
and offers no decision. Its own curators decide it.

## 8. Validations: checks of catalog records

*For curators (in their category custody), digitization curators and admins.*

![Validations grouped by defect](images/validations.png)
*Screenshot: Validations grouped by defect, one item open with its Defects card
(Outstanding, Denied, Accepted), Recheck and Enter page count…*

After approval, VERA runs **validation rules** over each catalog record: is the page count there,
are required fields filled in, and so on. A rule that finds a problem records a **defect**, and the
item waits on **Validations** (*Review needed*). The page also lists items that a
**restriction** rule forbids.

VERA does not edit catalog records. A defect is repaired **in the catalog**; VERA then reads the
record again. The only fact you enter in VERA is a page count you counted yourself.

Filters: **Review**, **Category**, Forbidden, Defect, Priority, Project, Waiting since. Group by
**category** or by **defect**.

### What you can do with a defect

| Situation | What to do |
|---|---|
| The record is wrong and can be fixed | Repair it in the catalog (**Open in the catalog ↗**), then press **Recheck**. A defect the check no longer finds needs no verdict |
| The page count is missing | **Enter page count…**, type **Pages, counted** and press **Save and recheck** |
| The defect does not matter for scanning | **Accept**: tick **Which to accept**, optionally add a **Note** (*why this is tolerable*) |
| The defect is serious and the item should not be scanned like this | **Deny…**: tick **Which are substantial**, fill in **What they are told** (the askers read it) and optionally an **Internal note** |
| You accepted by mistake | **Revoke** puts the item back in review |

When every current defect is accepted, the item becomes Ready. A denial lasts until the defect is
gone: repair the record in the catalog and press **Recheck**, and the denial lapses by itself.

A defect accepted once stays accepted when later checks find the same defect again. Only a new
defect needs a new verdict.

### Forbidden items

A restriction is set by a rule, never by a person (for example a copyright rule). You cannot rule
on a forbidden item. If you think the rule does not fit:
- press **Ask to overrule…** to write to the people who may overrule it (administrators);
- if a recheck no longer finds the restriction, it disappears by itself.

Its askers see *Not available*.

From the item's **More** menu you can also **Reclassify — category, priority…** or **Cancel…**
(see the next section).

## 9. Looking after the items in your custody

*For curators (in their category custody), digitization curators and admins. These actions are
on the **Documents** page, in the record pane, most of them under **More**.*

### Reclassify

**Reclassify — category, priority…** changes the category and priority of the current attempt,
until it is scanned. If you move it into a category outside your custody, it is handed over: it
leaves your queues, its new curators take it, and you cannot bring it back.

### Put on hold and resume

**Cancel…** holds the item where it is:
1. Fill in **Reason** (every asker reads it, for example *Postponed — will be scheduled next
   quarter*) and optionally an **Internal note**.
2. Confirm with **Cancel it**.

If the item is on a list, it comes off the list. Its askers see *On hold*. An item already scanned
cannot be held.

**Resume…** lifts the hold. The item returns to the pool, not to its old list, and is Ready once
nothing else stands in its way.

### Publish: add the link

When an item is Digitized, add where it can be read:
1. **Add link…** (under **More**).
2. Enter the scan's address or its PID (for example `uuid:…`).
3. Press **Save**.

The first link makes the item **Published**, and its askers see *Available*. An item can hold
several links; the first is **primary**. For each link you can **Replace link…**, **Make
primary** or **Remove link…** (the last link cannot be removed; replace it instead).

### Recheck and relink

- **Recheck** (on **Validations**) reads the catalog record again and reruns all
  checks. Use it after the record was repaired in the catalog. Bulk **Recheck…** on **Documents** opens a confirmation dialog. Choose **Start recheck**; VERA starts a run and opens it. Choose
**Download items** on the run; the **Errors · N** tab and downloaded file list every item and error,
not only the six shown in the drawer.
- If the catalog replaced the record with another one, the document shows *Replaced in the
  catalog* or *No longer in the catalog*. **Relink…** connects the document to the right record by
  its catalog ID; its requests and history are kept.

### Items that could not be added

If reading an item from the catalog failed (*Could not be added*), group Documents **by batch**
and press **Retry failed** on the batch.

## 10. Categories and custody

*For curators, digitization curators and admins.*

![Categories tree](images/categories.png)
*Screenshot: the Categories tree with a leaf selected, its figures, Documents here and Custody,
and the actions + Child category, Refine…, Edit…, Grant custody….*

Categories are the **lines of work**, arranged in one tree. Documents are always classified on a
**leaf**, a category with no subcategories. A category also decides **custody**: whoever holds
custody of a category looks after everything below it.

The tree starts at **All categories**. **Show** chooses the figure next to each category
(documents, pages, ready, share in the mix…). Select a category to see its figures, the shares of
its children in the selected mix, **Documents here** (on a leaf) and **Custody**. **Needs
attention** lists sets of shares that do not add up and branches nobody looks after.

You can change the tree only inside your own custody; only an administrator changes the top
level.

| Action | What it does |
|---|---|
| **+ Child category** | a new category under the selected one. Not offered on a leaf that already holds documents: refine it instead |
| **Refine…** | splits a leaf that holds documents: creates its first child and moves every document into it (each move is logged); the child takes the leaf's whole share |
| **Edit…** | rename or move a category; it moves with everything below it and starts with no share in its new place |
| **Delete…** | only an empty leaf: no subcategories, no documents, no intention scoped to it |
| **Grant custody…** | choose the people (**Add a person…**) and groups (**Add a group…**) who look after this category, then **Save custody** |

A new or moved category has **no share** in any mix until a planner gives it one; until then its
set is flagged under Needs attention.

## 11. Projects

*Project users, curators, digitization curators and admins open the Projects page. Any member of a
project can propose into it.*

![A project's page](images/project-page.png)
*Screenshot: a project's own page with Against the target, About, Members, Proposals, Lists and
What it funded, and the actions Approve…, Reject…, Edit.*

A **project** is money and a deadline: for example a grant to digitize regional periodicals.
Members propose documents into it, and a curator decides whether it goes ahead.

**Projects** shows active and upcoming projects as cards, and ended and rejected ones in tables.
Filters: Decision, Period, Pace, Project dates, Time elapsed, Delivered.

### Starting a project

1. On **Projects**, press **New project**.
2. Fill in **Name**, **Description** (what it is for), **Starts** and **Ends** (both required),
   and optionally **Target pages**.
3. Press **Propose project**.

The project is **Proposed**, and you are its **manager** and only member.

### Members

On the project's page, in **Members**, press **Edit**:
- choose the **Manager** (edits the project and its members; always a member);
- **Add a person…** or **Add a group…** (everyone in the group is a member while they are in it);
- **Save members**.

Members can propose into the project while it is Proposed or Approved. Removing a member keeps
what they proposed. A member without the project user role can propose into the project and see
its documents on My Documents, but cannot open the project's page.

### Deciding a project

*For curators, digitization curators and admins.*

- **Approve…** shows first what it approves and what it skips, then asks for a **Priority** (set
  once for good). Pending proposals in it wait on Requests, marked *after the project's approval*,
  for a curator to place each in a category. Proposals with an existing copy are decided one by
  one as rescans.
- **Reject…** needs a **Reason**, which every member reads. Its pending proposals are declined
  with that reason. Rejected is final; to try again, start a new project.

### After approval

The manager can still **Edit** the dates and the target (a grant can be extended); the decision
and priority stay. **Delete…** is possible only while nothing has been proposed into the project.

The project's page shows its progress **Against the target** (on pace or behind pace), its
**Proposals**, the **Lists** its items are on, and **What it funded**. **Message manager…** writes
to its manager.

## 12. Intentions and category mixes

*Digitization curators and admins plan here; project users see the intentions of their projects.*

![Intentions board](images/intentions.png)
*Screenshot: the Intentions board with the columns Targets, Output and Repeats, and a card showing
Planned, Delivered and the pace verdict.*

An **intention** says what the library aims to digitize in a period: a scope (which work, which
categories) and optionally a page target and a **mix** (the proportions between categories).
Nothing is attached to an intention: every item that matches its scope counts towards it.

Each intention shows three figures in pages:

| Figure | What it counts |
|---|---|
| **Planned** | items in scope on a list that starts within the intention's period |
| **Delivered** | the planned items digitized within the period |
| **Output** | every item in scope digitized within the period |

With a target, the card reads **On pace** or **Behind pace** while it runs, **Fully planned**
when the lists already cover the target, and **Target met** or *Ended — N pp short* at the end.
**Overall** counts everything, with no target and no end; it cannot be archived or deleted.
Each project has an intention of its own, listed once the project is decided.

### Creating an intention

1. On **Intentions**, press **New intention**.
2. Fill in the name and description, which work it counts (**All work — with or without a
   project**, **No project**, or one project), the **Categories** (the whole tree or one subtree),
   any conditions on document properties, **Counts from** (fixed once created), **Ends** (empty: no
   end), **Target pages** and the **Mix** (Primary, a snapshot, or **No mix — count output only**).
3. Press **Create intention**.

To count from another day later, make a new intention from it (**Count from another date — make
a new intention from this one**). **Archive** keeps an intention exactly as it was, read-only.
**Delete…** removes it; lists generated with it keep its name.

The **Repeats** column holds repeats: an administrator can set one (**New repeat**) to make a new
intention every week, month or quarter automatically.

### Generating from an intention

On an intention behind pace, **Generate catch-up — N pp** opens list generation with the pages
needed to catch up. **Generate a list** and **Generate correcting list…** are also offered on the
card. See [Generating a draft](#generating-a-draft).

### Category mixes

**Category mixes** holds the mixes: the percentages per set of sibling categories. Every save is
a new revision; a revision can be named as a snapshot. One active mix is **Primary**, offered
wherever a mix is needed. A set adds up to at most 100 %; what is left is *unallocated* and
flagged; 0 % means deliberately excluded. The Categories tree can show any mix with its picker.

## 13. Digitization lists

*For digitization curators and admins.*

![Digitization Lists with a list open](images/lists.png)
*Screenshot: Digitization Lists with an overdue list flagged, one list open with its tiles, On this
list, Counts towards and the actions Edit, Start now…, Mark Done…, Export….*

A **digitization list** is what the scanning room works through in a period. Each list has a
number (for example **L-2026-014**), a name, dates and items.

| List state | Meaning |
|---|---|
| **Planned** | its start date is still ahead; its items read *Planned* |
| **In progress** | from its start date; its items read *In progress*. Nobody has to do anything on the day |
| **Done** | marked Done; its items are Digitized and the list is history |

Open lists (planned and in progress) come first, newest first, and done lists below them. The
watchlist **Current** shows only planned and in-progress lists. Filters: **State**, **Needs
attention** (Overdue, Blocked members, Empty, Late copy, Review needed), Runs. The page also shows
how many items are **ready to list**.

### The pool

Only items in the **pool** can be listed: Ready, on no other list, with nothing standing in the
way. An item still in review joins the pool once review lets it through. An item is never on two
lists at once.

### Building a list

1. On **Digitization Lists**, press **New list**.
2. Fill in **Name** (for example *Periodicals, October*), **When it starts** (**Starts now** or a
   date), when it **ends**, and optionally **Target pages**.
3. On the left, **Ready to list** shows the pool. Search it, narrow it by category or by
   document properties (for example size A4), pick items and press **Add**.
4. On the right, **On this list** shows the members; take any off with **Take off**.
5. **Counts towards** shows which intentions the list will count for, worked out from its items
   and start date.
6. Press **Save**.

If someone else listed one of your items meanwhile, saving is refused for that item: it is no
longer in the pool.

**From Documents:** filter Documents, **Select** rows, and in **Actions** choose **New list from
these** or **Add to list**. VERA says how many it can take (*7 of 10*) and why not the rest (*Not
Ready*, *On another list*, *Stopped by a gate*, *Already on this list*). The editor then opens
with the pool filtered like Documents.

A list holds at most 500 items for a digitization curator.

### Generating a draft

A fresh installation ships the *PriorityThenMix* implementation, but has no instance of it. Once
an administrator creates and enables a list-generator instance, the editor offers **Generate…**:
1. Choose the generator (**Using**), the intention to **Shape by** (Overall by default), the
   **Pages** wanted and optionally the top **Categories** to keep to.
2. Press **Generate draft**. The picks appear marked as generated, highest priority first, then
   the oldest request, filling each category's share of the mix. A category that runs short is
   reported with the reason.
3. **Use this draft**, then adjust by hand and save. Nothing is saved until you save the list.

Without a generator, lists are built by hand.

### Running a list

On the list's pane:
- **Start now…** starts a Planned list today.
- **Edit** opens the editor (dates, name, members) until the list is Done.
- An item marked *⚠ Blocked since listing* was stopped by a check after it was listed (forbidden,
  review needed, denied in review). It stays on the list until you take it off in the editor; it
  then returns to Enqueued until the problem is cleared.
- An item the scanning room could not scan: open its **⋯** menu and choose **Could not be
  digitized…**, with a **Message** every asker reads (for example *Pages too tightly bound to open
  safely; sent to conservation*). It stays on the list, marked, and Mark Done does not move it.
- **Cancel…** on an item takes it off and holds it (see
  [Put on hold](#put-on-hold-and-resume)).
- **Message list author…** (on an item in Documents) writes to whoever made the list.

### Marking a list Done

A list past its end date and not marked Done is **overdue**. When the scanning room is through:
1. Mark first the items that could not be digitized.
2. Press **Mark Done…**. VERA shows what will happen: how many items move to Digitized, how many
   stay held, what is blocked.
3. Confirm.

Every open item on the list becomes **Digitized** that day. Done is final: the list stays as
history and cannot be deleted.

### Deleting a list

**Delete…** removes a list that is not Done; no reason is needed. Its items return to the pool
(or to Enqueued if something now stops them), and each keeps the list's number in its history.

### Exporting and handing a list to the scanning room

On a list, **Export…** offers the export profiles, for example **For scanning** (CSV: shelf mark, barcode, title,
volume and pages, sorted by shelf mark) and **Overview** (XLSX). The export runs as a
task: follow it under **Tasks running** at the foot of the sidebar or on **My Tasks** (admins:
**Tasks**). When it ends you are notified (watchlist **My finished tasks**) and download the file
in one click from the notification or from the run's **Result files**. Requests, Documents
Validations and My Tasks export by their filter, and Documents its selected rows, always within
your role's row limit. Readers cannot export.

A list can also reach the scanning room by itself: an administrator can set up a hook that sends
the list's export (the *For scanning* CSV, say) by email or another way when the list starts (see
the administrator guide, *Hooks*).

## 14. Watchlists and notifications

A **watchlist** is a saved filter on one page. It shows every record that matches now, and tells
you what is **new** since you last opened it.

### Saving a watchlist

![Saving a watchlist](images/watchlist-save.png)
*Screenshot: the tab Current search opened, with Save this filter as a watchlist, the name field
and Save watchlist.*

1. Set the filters you want on a page (for example **Status: Scheduled** on My Documents).
2. A tab **Current search** appears above the list. Open it.
3. Under **Save this filter as a watchlist**, type the **Watchlist name** and press **Save
   watchlist**.

The watchlist appears as a tab above the list, beside **All**. To change it later, open its tab:
**Update watchlist** saves the new filter, **Save new watchlist** makes another one.

Besides your own (personal) watchlists, an administrator shares **system watchlists** with groups
or roles. You see them as tabs too. **Save a personal copy** makes your own copy of one. A new
VERA has them ready for each role:

| Page | System watchlist | For |
|---|---|---|
| My Documents | **Available to read** | everyone |
| Requests | **Awaiting a decision**, **Several askers** | curators, digitization curators |
| Validations | **Review needed** | curators, digitization curators |
| Documents | **Urgent, no copy**, **Could not be added** | digitization curators |
| Digitization Lists | **Current** | digitization curators |
| Projects | **Active** | project users, digitization curators |
| My Tasks (admins: Tasks) | **My finished tasks** | curators, digitization curators, admins |
| Tasks | **Failed in the last 7 days**, **Running**, **Finished, started by hand** | admins |
| Categories | **Without custody** | admins |

**Running** only catches long runs (a catalog load, say): a short export ends before it could show
there. **My finished tasks** tells you when your own task ends.

### What is new

- A record is **new** in a watchlist when it starts to match, since you last opened that
  watchlist. Its tab shows **+N**; opening it marks those entries as seen.
- The sidebar badge counts the page's watchlists with something new (not the records).
- Opening the watchlist marks its entries as seen. Receiving an email does not.

### Being told: Preferences → Watchlists

![Preferences, Watchlists](images/preferences-watchlists.png)
*Screenshot: Preferences → Watchlists with Allow notifications in this browser and the table Your
watchlists with the Delivery switches.*

In **Preferences → Watchlists** (also in the user menu) you see **Your watchlists**: your
personal ones and the system ones you can use. For each you choose, channel by channel, whether
to be told:
- **Browser push**: on for every watchlist, once you press **Allow notifications in this
  browser** and allow it in the browser. Nothing is pushed before that.
- **Each delivery channel** the library has set up (for example email through the library's mail
  server, or a chat), shown by its name. These are **off** until you switch them on. If a channel
  cannot reach you (no email on your account), it says so.

You are told when a record **enters** the watchlist, not when one in it changes. What matched when
you switched a channel on is not sent. Mails are collected: at most one email per 15 minutes,
grouped by watchlist, with a subject and the records, leaving out what you opened meanwhile; they
are written in your language. A push names the first three records and *+N more*; clicking it
opens Preferences → Watchlists. A finished task's notification offers its file for download
directly.

**No browser notifications?** On **Preferences → Watchlists** press **Send a test notification**.
If VERA says the push service accepted it but nothing appears, allow notifications in the
browser's and the operating system's settings (Do Not Disturb, say). *This browser blocks VERA's
notifications* means the browser has blocked them for this site.

Here you can also rename (**Rename**), reorder (**Move up**, **Move down**) and delete (**Delete**)
your personal watchlists. Deleting a watchlist does not touch the records it matched.

If an administrator changes the filter of a system watchlist you receive, its delivery pauses
until you confirm with **Review changed filter and resume**.

### Preferences → Notifications

- **Do not send notifications** stops every notification, watchlist and automatic email alike.
  Your individual choices are kept for when you clear it.
- **Turn off a channel everywhere**: **No** *channel name* (for example browser push or email) for
  every watchlist, and **No Hook email** for every automatic email, including future ones.
- **Hook emails**: automatic emails an administrator has set up for you (for example when your request
  is decided or a document you asked for is published). Switch each one on or off.

### The link in every email

Every notification VERA sends you ends with a link to manage notifications. It works for 30 days,
**without logging in**, and opens a page **Email notifications** where you can:
- set **Do not send notifications**;
- turn a channel off everywhere, or **No Hook email**;
- switch individual automatic emails off, or **Turn off all current Hook emails**;
- from a watchlist's email, **Stop notifications for "…"** that watchlist.

If you are logged in as yourself, the link opens your Preferences instead. If you are logged in as
someone else, it says so and changes nothing.

## 15. Writing to other people

VERA does not carry conversations: **Message…** actions open your own mail with the
recipients and a link to the record filled in. You write and send it yourself; VERA keeps none of
the text. The recipients come from the record, so you never type an address:

| On | Action | Goes to |
|---|---|---|
| a proposal or an item in review | **Message askers…** | its askers |
| a forbidden item | **Ask to overrule…** | the people who may overrule the restriction |
| a project | **Message manager…** | its manager |
| a listed item | **Message list author…** | whoever made the list |

The dialog shows who it will reach; people the channel cannot reach are left out and named.
These actions appear only when an administrator enables the *Mail* plugin. A fresh installation
has this instance disabled.

## 16. Preferences

Open **Preferences** from the user menu. Your preferences follow you to any browser you log in
from.

| Tab | What is there |
|---|---|
| **Watchlists** | your watchlists, how you are told about them, and **Send a test notification** ([section 14](#14-watchlists-and-notifications)) |
| **Notifications** | Do not send notifications, channels off everywhere, Hook emails |
| **Display** | **Language** (Czech or English), **Appearance** (System, Light, Dark), **List density** (Comfortable, Compact), **Date format** (ISO, Local), **Opening tabs** (which watchlist tab each page opens on, or the last used), and the sidebar on this device |
| **Account** | your name, email, **Sign-in identities**, **Your roles**, **What you can do** and **Views you can open** |

**Changing the language:** **Preferences → Display → Language**. The login page also offers the
language; a choice made there becomes yours.

## 17. When something does not work

| You see | What it means |
|---|---|
| **No access yet** | your account has no role yet; ask the library |
| **You cannot open …** | your roles do not include that page; ask an administrator if you need it |
| *This document is not within your reach* / *This request is no longer within your reach* | the record is outside your custody or projects, or was decided meanwhile |
| *Someone has decided it meanwhile.* | another curator was quicker; the list refreshes |
| **Daily proposal limit reached** | try again tomorrow |
| *Type at least 3 characters.* (catalog search) | the catalog is searched from three characters; type more |
| *Showing the first 50 results — narrow the search.* | there are more results; add a word of the title or search by record ID |
| a strip at the top of the page | a system announcement from the administrator; it goes when it ends |
| **VERA is not available right now** | the server did not answer; nothing you saved is lost; try again in a moment |
| **Something went wrong** | **Reload** the page, or **Copy details** for whoever looks after VERA |

Every refusal tells you why in your language. If an action you expect is missing, you probably do
not hold the role or custody for it: missing actions are hidden, not greyed out.

