# Values

Machine values exposed in VERA’s API and hook payloads, with the Czech and English labels
shown to people. Values whose meaning is already defined by a lifecycle rule link to that rule.

<!-- generated:values -->
### Request decision

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Pending` | Čeká | Pending | open for a curator to decide |
| `Approved` | Schváleno | Approved | curator chose a category; VERA starts the work |
| `Denied` | Zamítnuto | Denied | curator declined it and records a reason for askers |
| `Withdrawn` | Staženo | Withdrawn | asker cancelled the open request |

### Iteration progress

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Enqueued` | Ve frontě | Enqueued | approved; waiting for VERA to read its catalog record |
| `IngestFailed` | Nepodařilo se přijmout | Could not be added | catalog ingest failed; retry or correct the source before work proceeds |
| `Ready` | Připraveno | Ready | ingest completed and gates permit scheduling |
| `Planned` | Naplánováno | Planned | placed on a digitization list or schedule |
| `InProgress` | Probíhá | In progress | a worker is scanning the item |
| `Digitized` | Digitalizováno | Digitized | scanning finished; validation and publication can follow |
| `Published` | Zveřejněno | Published | the digitized result is available to readers |

### Displayed status badge

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Declined` | Zamítnuto | Declined | [`STAT-badge`](status.md#stat-badge) — the request was denied before an iteration existed |
| `Withdrawn` | Staženo | Withdrawn | [`STAT-badge`](status.md#stat-badge) — the requester withdrew the ask before work began |
| `AwaitingReview` | Čeká na rozhodnutí | Awaiting a decision | [`STAT-badge`](status.md#stat-badge) — a curator has not decided the request |
| `BeingAdded` | Přijímá se | Being added | [`STAT-badge`](status.md#stat-badge) — an approved request is waiting for catalog ingest |
| `Cancelled` | Pozastaveno | Cancelled | [`STAT-badge`](status.md#stat-badge) — work was cancelled by a decision |
| `NotDigitizable` | Nebylo možné digitalizovat | Could not be digitized | [`STAT-badge`](status.md#stat-badge) — work was stopped because the item cannot be digitized |
| `Forbidden` | Zakázáno | Forbidden | [`STAT-badge`](status.md#stat-badge) — a restriction blocks work until an administrator overrides it |
| `ValidationDenied` | Zamítnuto při validaci | Denied in review | [`STAT-badge`](status.md#stat-badge) — a validator denied a current defect |
| `ReviewNeeded` | Potřebuje validaci | Review needed | [`STAT-badge`](status.md#stat-badge) — current defects still need validation |
| `Enqueued` | Ve frontě | Enqueued | [`STAT-badge`](status.md#stat-badge) — approved; waiting for VERA to read its catalog record |
| `IngestFailed` | Nepodařilo se přijmout | Could not be added | [`STAT-badge`](status.md#stat-badge) — catalog ingest failed and needs retry |
| `Ready` | Připraveno | Ready | [`STAT-badge`](status.md#stat-badge) — ingest completed and gates permit scheduling |
| `Planned` | Naplánováno | Planned | [`STAT-badge`](status.md#stat-badge) — placed in a digitization schedule |
| `InProgress` | Probíhá | In progress | [`STAT-badge`](status.md#stat-badge) — a worker is scanning the item |
| `Digitized` | Digitalizováno | Digitized | [`STAT-badge`](status.md#stat-badge) — scanning finished; publication can follow |
| `Published` | Zveřejněno | Published | [`STAT-badge`](status.md#stat-badge) — the digitized result is available to readers |

### Validation

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Needed` | Potřebná | Needed | one or more current defects lack an accepted verdict |
| `Denied` | Zamítnuta | Denied | a current defect has a denied verdict |
| `Approved` | Schválena | Approved | every current defect has an accepted verdict |
| `NotRequired` | Nepotřebná | Not required | the iteration has no defects to review |

### Review

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Needed` | Potřebuje validaci | Review needed | the iteration has defects not yet accepted |
| `Denied` | Zamítnuto při validaci | Denied in review | a current defect was ruled substantial |
| `Approved` | Přijato | Accepted | all current defects were accepted |
| `Forbidden` | — | — | a restriction prevents the iteration from proceeding |

### Priority

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Low` | Nízká | Low | schedule after higher urgency work |
| `Normal` | Běžná | Normal | use the ordinary scheduling order |
| `High` | Vysoká | High | schedule ahead of normal work |
| `Urgent` | Naléhavá | Urgent | schedule ahead of all lower priorities |

### Identifier type

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `catalogId` | ID v katalogu | Catalog ID | the catalog record's identifier |
| `nbn` | ČNB | NBN | the Czech National Bibliography number |
| `isbn` | ISBN | ISBN | a book's international identifier |
| `issn` | ISSN | ISSN | a serial publication's international identifier |
| `barcode` | Čárový kód | Barcode | the library's barcode value |
| `shelfMark` | Signatura | Shelf mark | the item's shelf location |

### Material type

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Periodical` | Periodikum | Periodical | a serial publication with issues |
| `Monograph` | Monografie | Monograph | a standalone publication |
| `Manuscript` | Rukopis | Manuscript | a manuscript or archival item |
| `Map` | Mapa | Map | a cartographic publication |

### List state

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Planned` | Naplánovaný | Planned | created for future work; members are not yet being processed |
| `InProgress` | Probíhá | In progress | members are being digitized; newly taken items join this list |
| `Done` | Hotový | Done | marked done; open items became Digitized and the list is history |

### Project state

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Proposed` | Navržený | Proposed | awaiting the deciding curator |
| `Approved` | Schválený | Approved | approved; its intentions can guide work |
| `Rejected` | Zamítnutý | Rejected | declined; it cannot guide work |

### Project period

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Upcoming` | Nadcházející | Upcoming | the start date is in the future |
| `Active` | Probíhající | Active | today falls within the project's dates |
| `Ended` | Skončený | Ended | the end date has passed |

### Intention kind

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Target` | Cíle | Targets | sets a page target used to measure pace |
| `Output` | Výstup | Output | records intended output without a target |
| `Repeat` | Opakování | Repeats | creates a separate intention for each period |

### Intention state

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Running` | Probíhá | Running | its period includes today |
| `Upcoming` | Nadcházející | Upcoming | its period starts later |
| `Ended` | Skončený | Ended | its period has passed and its result is retained |

### Existing copy

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `CheckFailed` | Kontrola selhala | Check failed | the registry could not be checked; retry the lookup |
| `Unmapped` | Nepřiřazeno | Unmapped | the registry returned a state VERA does not map |
| `Planned` | Plánováno | Planned | another copy is scheduled for digitization |
| `InProgress` | Probíhá | In progress | another copy is being digitized |
| `Digitized` | Digitalizováno | Digitized | another copy has been scanned |
| `Published` | Zveřejněno | Published | another copy is already available |
| `None` | Bez digitalizátu | No copy | the registry found no digital copy |

### Run state

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Running` | Běží | Running | work is still executing and may change records |
| `Done` | Hotovo | Done | all run work finished without errors |
| `DoneWithErrors` | Hotovo s chybami | Done with errors | run work finished but some items need attention |
| `Failed` | Selhalo | Failed | the run stopped on an error and may be rerun |
| `Cancelled` | Zrušeno | Cancelled | a person stopped the run before completion |
| `Skipped` | Přeskočeno | Skipped | the run did not start because its overlap rule skipped it |

### Run trigger

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `schedule` | Plán spouštění | Schedule | started when its configured cadence came due |
| `approval` | Při schválení | On approval | started by a curator's approval |
| `manual` | Spuštěno člověkem | Started by a person | started by a person from its available action |
| `repeat` | Opakování záměru | Intention repeat | started when a repeating intention produced an occurrence |

### Plugin kind

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Identity` | Identita | Identity | authenticates people and supplies their identity |
| `Input` | Vstup | Input | collects a proposed item from a person |
| `Identifier` | Identifikátor | Identifier | recognizes and normalizes one identifier type |
| `Harvester` | Sběrač | Harvester | finds records and proposes them |
| `CatalogAdapter` | Katalogový adaptér | Catalog adapter | reads catalog records and can keep a searchable mirror |
| `PropertySource` | Zdroj vlastností | Property source | fills a property when the catalog has no value |
| `Registry` | Registr | Registry | checks whether a digital copy already exists |
| `Validation` | Validace | Validation | checks whether a record is complete enough to digitize |
| `Restriction` | Omezení | Restriction | blocks digitization under rights or embargo rules |
| `Custody` | Správa | Custody | routes approved requests to a responsible custody |
| `Classifier` | Klasifikátor | Classifier | suggests the category for an approval decision |
| `ListGenerator` | Generátor seznamů | List generator | selects eligible work for a digitization list |
| `Link` | Odkaz | Link | turns an identifier or URL into a canonical record link |
| `PublicationDetector` | Detektor zveřejnění | Publication detector | finds where a scanned item was published |
| `Message` | Zpráva | Message | hands a conversation to a mail or chat service |
| `DeliveryChannel` | Doručovací kanál | Delivery channel | sends hook notifications through a configured channel |
| `ExportProfile` | Exportní profil | Export profile | chooses export fields and format options |

### Plugin trigger

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `OnProposal` | při návrhu | on proposal | lets proposal handling call the plugin as it evaluates an ask |
| `OnIngest` | při příjmu | on ingest | lets ingest handling call the plugin after reading a catalog record |
| `OnRecordChange` | při změně záznamu | on record change | calls the plugin after a watched record changes |
| `OnSchedule` | podle plánu | on schedule | starts the plugin automatically at its configured cadence; its overlap rule applies |
| `OnDemand` | na požádání | on demand | makes the plugin available to an action that requests it |
| `OnLogin` | při přihlášení | on login | calls the plugin while VERA resolves a person's sign-in |
| `OnEvent` | při události | on event | calls the plugin for an event declared by its subscription |

### Property type

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `text` | Text | Text | stores words; filters match text values |
| `number` | Číslo | Number | stores a number with an optional unit; filters can use a range |
| `yesNo` | Ano / ne | Yes / no | stores a true or false fact |
| `date` | Datum | Date | stores a calendar date and supports date-range filters |
| `enum` | Jedna z hodnot | One of a set of values | stores one configured value, or several when the property is a list |

### Property visibility

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `public` | Veřejná | Public | readable wherever the record is visible, including My Documents |
| `staff` | Interní | Staff | readable only in staff record details |

### Permission scope

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `custody` | ve správě | in custody | limits the grant to records in the named custody |
| `project` | v projektech | in projects | limits the grant to records belonging to the named project |
| `managed` | vedené projekty | managed projects | limits the grant to projects held by the role |
| `any` | vše | all | lets the grant reach every record of its kind |

### Hook delivery state

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `waiting` | — | — | queued for its due time or a retry |
| `gave_up` | — | — | every attempt failed; waits for a person to retry or discard |
| `sent` | — | — | the channel accepted the delivery |
| `discarded` | — | — | a person discarded it; no more retries will run |
| `suppressed` | — | — | delivery was withheld by a recipient or hook rule |

### Watchlist audience kind

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `personal` | Jen já | Only me | only its owner sees the saved filter |
| `everyone` | Každý, kdo pohled otevře | Everyone who opens the view | anyone with access to the source view can use it |
| `some` | Některé skupiny a role | Some groups and roles | only selected groups and role holders can use it |

### Announcement severity

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `info` | Informace | Information | adds a general service update without signaling urgency |
| `warning` | Varování | Warning | asks people to take notice of a service condition |
| `outage` | Odstávka | Outage | tells people to expect the affected service to be unavailable |
<!-- /generated:values -->
