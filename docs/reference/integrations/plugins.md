# Plugins

Everything VERA asks of the outside world, and every rule that can change, is a plugin. The acts
are in [acts](../access/acts.md#plugins).

#### PLG-model

A plugin has three levels:
- a **kind**, the job it does;
- an **implementation**, the code, which comes in versions;
- an **instance**, one configured use of a version, with its configuration, its secrets, its
  triggers and VERA's own settings for it.

Several instances of one implementation may run side by side (one catalog adapter per catalog).

#### PLG-instance-limit

An implementation may declare the most instances it allows in its descriptor. VERA refuses a
new instance once that many already exist. There is no minimum for an implementation: minimums
are rules over a kind, such as [ACCESS-last-identity](../access/people.md#access-last-identity).

#### PLG-kinds

| Kind | Its job |
|---|---|
| Identity | a way to log in |
| Input | a way of entering items in the propose dialog |
| Identifier | one identifier type: recognises, checks and normalises a value, and names the type |
| Harvester | finds new documents and proposes them, as its agent |
| Catalog adapter | reads catalog records: page counts, material type, units |
| Property source | supplies a value the catalog lacks |
| Registry | says whether a copy already exists somewhere |
| Validation | checks a record is complete enough to digitize, and finds defects |
| Restriction | forbids digitizing (copyright, embargo); only an administrator overrules it |
| Custody | places proposals in request custodies |
| Classifier | suggests the category a proposal is approved into |
| List generator | drafts a digitization list for an intention |
| Link | turns a PID or a viewer's address pasted into *Add link…* into the canonical link, and names where it is |
| Publication detector | finds where a digitized item was published and adds the link, as its agent; never removes one |
| Message | where a message act hands a conversation to |
| Delivery channel | where a hook sends: email, chat, webhook, file |

The kinds are listed, here and on Plugins, in the order a document meets them: login, asks
arriving, facts, copies, gates, routing, planning, publishing, then communication.

#### PLG-declares

Each version declares what it supplies: the rules it checks, the properties and their tiers, the
registry states it reports, the identifier types it resolves, its agent and where its proposals
enter, its generator class, its channel interface and whether and how it reaches a person (by
the account's email, or by a handle from an identity claim), its input mode or its login entry. It also
declares the configuration keys it needs and the triggers it accepts.

#### PLG-triggers

An instance runs on one or more triggers: on proposal, on ingest, on record change, on schedule,
on demand, on login, on event. A new instance gets every trigger its version accepts, except a
schedule.

#### PLG-run-items

A run of an instance, by hand, again or on a schedule, covers a set fixed when it starts, and its
item count is the size of that set. A catalog adapter's or a harvester's set is what its first call
answers, so its count is 0 until then. Documents *still in play* are those with an open request or
an iteration not yet published.
- **Catalog adapter:** the records `sync` or `changes` answers that VERA holds; each runs its
  record-change triggers ([PLG-api-record-change](plugin-api.md#plg-api-record-change)).
- **Registry:** the copies of documents still in play.
- **Validation** and **Restriction:** the instance's rules over documents still in play.
- **Property source:** documents still in play that lack one of its properties.
- **Harvester:** what `harvest` finds from its cursor, proposed as its agent.
- **Publication detector:** digitized iterations not yet published; it adds each link it finds that
  the iteration does not have yet, and never removes one.

#### PLG-contract

Each version declares the contract version it was built for. VERA 1.0.0 runs contract 1.0; a
version that needs a newer minor or another major can be installed but not used.

#### PLG-secrets

Secret configuration values are never sent back to the browser. A blank secret field on save
keeps the stored value.

#### PLG-upload

Uploading plugin code reads the package first and shows what it declares: for a new version, what
it adds and retires against the version in use. Installing adds the implementation or the version.
No instance moves with it.

#### PLG-upgrade

*Move to v…* moves an instance to a newer installed version that VERA can run. It first lists
what the new version adds and retires.

*Move to v…* is on the instance's drawer, so instances move one at a time.

Each instance sets its own property tiers, which of a registry's states count as an existing
copy, and a harvester's agent: its name and where what it finds enters. The implementation's
declarations are the defaults. Moved to another version, an instance keeps its choices for what
both declare; what is new takes the new version's default, and what is retired goes.

A Custody rule places into one of the request custodies on User management, picked in the rule
editor; it never names one by free text
([ACCESS-custody-by-plugins](../access/custody.md#access-custody-by-plugins)).

Configuration fields may be text, number, boolean, reference, table, choice or jq. A reference
can name a category, plugin instance, custody, role or export field. Table columns use the same
types, and may suggest document types already seen in VERA.

#### PLG-disable

Switching an instance off first says what stops, counted by the server, by kind. A generator, a
classifier or a Message instance that is the last of its kind takes its button away (*Generate*,
the suggestion, *Message…*).

#### PLG-delete

A deleted instance is kept so its runs still name it; its schedules are removed.

#### PLG-last-identity

The last enabled Identity instance cannot be disabled or deleted
([ACCESS-last-identity](../access/people.md#access-last-identity)).

#### PLG-order

Identity, Message and Classifier instances have an order. Identity's is the login page's,
Message's is the dialog's (the first is preselected), and for classifiers the first suggestion
wins.

#### PLG-bases

A Property source, Validation, Restriction, Classifier or Custody instance reads a record's catalog
data, which each catalog base writes its own way. Such an instance may be limited to some bases,
named as a catalog ID begins: `MZK01`, `MZK03`, `NKC01`. With no bases it reads every record. With
some, VERA does not call it for a record from another base, nor for a document with no catalog
record: there it is as if it were not enabled. The bases are set on Plugins with the instance's
configuration.

*Why:* an expression or a rule written for one base's cataloguing reads another's wrongly.

#### PLG-no-fixing

Validation and restriction plugins find; they never fix. A defect points to the catalog record,
which is repaired there and read again with *Recheck*.

#### PLG-delivery-hooks

A delivery channel's drawer lists the hooks that send through it to anyone with `hook.read`.
Disabling it says how many active hooks stop sending, and names them to anyone with `hook.read`.
