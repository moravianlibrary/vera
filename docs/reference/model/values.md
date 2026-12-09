# Values

Machine values exposed in VERA’s API and hook payloads, with the Czech and English labels
shown to people. Values whose meaning is already defined by a lifecycle rule link to that rule.

<!-- generated:values -->
### Request decision

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Pending` | Čeká | Pending | The request’s decision state. |
| `Approved` | Schváleno | Approved | The request’s decision state. |
| `Denied` | Zamítnuto | Denied | The request’s decision state. |
| `Withdrawn` | Staženo | Withdrawn | The request’s decision state. |

### Iteration progress

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Enqueued` | Ve frontě | Enqueued | The iteration’s progress along digitization. |
| `IngestFailed` | Nepodařilo se přijmout | Could not be added | The iteration’s progress along digitization. |
| `Ready` | Připraveno | Ready | The iteration’s progress along digitization. |
| `Planned` | Naplánováno | Planned | The iteration’s progress along digitization. |
| `InProgress` | Probíhá | In progress | The iteration’s progress along digitization. |
| `Digitized` | Digitalizováno | Digitized | The iteration’s progress along digitization. |
| `Published` | Zveřejněno | Published | The iteration’s progress along digitization. |

### Displayed status badge

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Declined` | Zamítnuto | Declined | [`STAT-badge`](status.md#stat-badge) |
| `Withdrawn` | Staženo | Withdrawn | [`STAT-badge`](status.md#stat-badge) |
| `AwaitingReview` | Čeká na rozhodnutí | Awaiting a decision | [`STAT-badge`](status.md#stat-badge) |
| `BeingAdded` | Přijímá se | Being added | [`STAT-badge`](status.md#stat-badge) |
| `Cancelled` | Pozastaveno | Cancelled | [`STAT-badge`](status.md#stat-badge) |
| `NotDigitizable` | Nebylo možné digitalizovat | Could not be digitized | [`STAT-badge`](status.md#stat-badge) |
| `Forbidden` | Zakázáno | Forbidden | [`STAT-badge`](status.md#stat-badge) |
| `ValidationDenied` | Zamítnuto při validaci | Denied in review | [`STAT-badge`](status.md#stat-badge) |
| `ReviewNeeded` | Potřebuje validaci | Review needed | [`STAT-badge`](status.md#stat-badge) |
| `Enqueued` | Ve frontě | Enqueued | [`STAT-badge`](status.md#stat-badge) |
| `IngestFailed` | Nepodařilo se přijmout | Could not be added | [`STAT-badge`](status.md#stat-badge) |
| `Ready` | Připraveno | Ready | [`STAT-badge`](status.md#stat-badge) |
| `Planned` | Naplánováno | Planned | [`STAT-badge`](status.md#stat-badge) |
| `InProgress` | Probíhá | In progress | [`STAT-badge`](status.md#stat-badge) |
| `Digitized` | Digitalizováno | Digitized | [`STAT-badge`](status.md#stat-badge) |
| `Published` | Zveřejněno | Published | [`STAT-badge`](status.md#stat-badge) |

### Validation

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Needed` | Potřebná | Needed | Validation status for an iteration. |
| `Denied` | Zamítnuta | Denied | Validation status for an iteration. |
| `Approved` | Schválena | Approved | Validation status for an iteration. |
| `NotRequired` | Nepotřebná | Not required | Validation status for an iteration. |

### Review

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Needed` | Potřebuje validaci | Review needed | The review queue state. |
| `Denied` | Zamítnuto při validaci | Denied in review | The review queue state. |
| `Approved` | Přijato | Accepted | The review queue state. |
| `Forbidden` | Forbidden | Forbidden | The review queue state. |

### Priority

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Low` | Nízká | Low | The urgency assigned to an iteration. |
| `Normal` | Běžná | Normal | The urgency assigned to an iteration. |
| `High` | Vysoká | High | The urgency assigned to an iteration. |
| `Urgent` | Naléhavá | Urgent | The urgency assigned to an iteration. |

### Identifier type

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `catalogId` | catalogId | catalogId | A value used to identify a document. |
| `nbn` | nbn | nbn | A value used to identify a document. |
| `isbn` | isbn | isbn | A value used to identify a document. |
| `issn` | issn | issn | A value used to identify a document. |
| `barcode` | barcode | barcode | A value used to identify a document. |
| `shelfMark` | shelfMark | shelfMark | A value used to identify a document. |

### Material type

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Periodical` | Periodikum | Periodical | The document’s material type. |
| `Monograph` | Monografie | Monograph | The document’s material type. |
| `Manuscript` | Rukopis | Manuscript | The document’s material type. |
| `Map` | Mapa | Map | The document’s material type. |

### List state

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Planned` | Naplánovaný | Planned | The lifecycle state of a digitization list. |
| `InProgress` | Probíhá | In progress | The lifecycle state of a digitization list. |
| `Done` | Hotový | Done | The lifecycle state of a digitization list. |

### Project state

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Proposed` | Navržený | Proposed | The project’s decision state. |
| `Approved` | Schválený | Approved | The project’s decision state. |
| `Rejected` | Zamítnutý | Rejected | The project’s decision state. |

### Project period

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Upcoming` | Nadcházející | Upcoming | The project’s time period. |
| `Active` | Probíhající | Active | The project’s time period. |
| `Ended` | Skončený | Ended | The project’s time period. |

### Intention kind

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Target` | Target | Target | The kind of planning intention. |
| `Output` | Output | Output | The kind of planning intention. |
| `Repeat` | Repeat | Repeat | The kind of planning intention. |

### Intention state

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Running` | Running | Running | The intention’s period state. |
| `Upcoming` | Upcoming | Upcoming | The intention’s period state. |
| `Ended` | Ended | Ended | The intention’s period state. |

### Existing copy

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `CheckFailed` | Kontrola selhala | Check failed | The registry evidence about an existing copy. |
| `Unmapped` | Nepřiřazeno | Unmapped | The registry evidence about an existing copy. |
| `Planned` | Plánováno | Planned | The registry evidence about an existing copy. |
| `InProgress` | Probíhá | In progress | The registry evidence about an existing copy. |
| `Digitized` | Digitalizováno | Digitized | The registry evidence about an existing copy. |
| `Published` | Zveřejněno | Published | The registry evidence about an existing copy. |
| `None` | Bez digitalizátu | No copy | The registry evidence about an existing copy. |

### Run state

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Running` | Běží | Running | The state of a plugin or job run. |
| `Done` | Hotovo | Done | The state of a plugin or job run. |
| `DoneWithErrors` | Hotovo s chybami | Done with errors | The state of a plugin or job run. |
| `Failed` | Selhalo | Failed | The state of a plugin or job run. |
| `Cancelled` | Zrušeno | Cancelled | The state of a plugin or job run. |
| `Skipped` | Přeskočeno | Skipped | The state of a plugin or job run. |

### Run trigger

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `schedule` | schedule | schedule | What starts a run. |
| `approval` | approval | approval | What starts a run. |
| `manual` | manual | manual | What starts a run. |
| `repeat` | repeat | repeat | What starts a run. |

### Plugin kind

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `Identity` | Identita | Identity | The kind of integration plugin. |
| `Input` | Vstup | Input | The kind of integration plugin. |
| `Identifier` | Identifikátor | Identifier | The kind of integration plugin. |
| `Harvester` | Sběrač | Harvester | The kind of integration plugin. |
| `CatalogAdapter` | Katalogový adaptér | Catalog adapter | The kind of integration plugin. |
| `PropertySource` | Zdroj vlastností | Property source | The kind of integration plugin. |
| `Registry` | Registr | Registry | The kind of integration plugin. |
| `Validation` | Validace | Validation | The kind of integration plugin. |
| `Restriction` | Omezení | Restriction | The kind of integration plugin. |
| `Custody` | Správa | Custody | The kind of integration plugin. |
| `Classifier` | Klasifikátor | Classifier | The kind of integration plugin. |
| `ListGenerator` | Generátor seznamů | List generator | The kind of integration plugin. |
| `Link` | Odkaz | Link | The kind of integration plugin. |
| `PublicationDetector` | Detektor zveřejnění | Publication detector | The kind of integration plugin. |
| `Message` | Zpráva | Message | The kind of integration plugin. |
| `DeliveryChannel` | Doručovací kanál | Delivery channel | The kind of integration plugin. |
| `ExportProfile` | Exportní profil | Export profile | The kind of integration plugin. |

### Plugin trigger

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `OnProposal` | při návrhu | on proposal | How a plugin run is started. |
| `OnIngest` | při příjmu | on ingest | How a plugin run is started. |
| `OnRecordChange` | při změně záznamu | on record change | How a plugin run is started. |
| `OnSchedule` | podle plánu | on schedule | How a plugin run is started. |
| `OnDemand` | na požádání | on demand | How a plugin run is started. |
| `OnLogin` | při přihlášení | on login | How a plugin run is started. |
| `OnEvent` | při události | on event | How a plugin run is started. |

### Property type

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `text` | text | text | The type of a document property. |
| `number` | number | number | The type of a document property. |
| `yesNo` | yesNo | yesNo | The type of a document property. |
| `date` | date | date | The type of a document property. |
| `enum` | enum | enum | The type of a document property. |

### Property visibility

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `public` | public | public | Who can see a property value. |
| `staff` | staff | staff | Who can see a property value. |

### Permission scope

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `custody` | custody | custody | Where a permission grant applies. |
| `project` | project | project | Where a permission grant applies. |
| `managed` | managed | managed | Where a permission grant applies. |
| `any` | any | any | Where a permission grant applies. |

### Hook delivery state

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `waiting` | waiting | waiting | The delivery state of a hook notification. |
| `gave_up` | gave_up | gave_up | The delivery state of a hook notification. |
| `sent` | sent | sent | The delivery state of a hook notification. |
| `discarded` | discarded | discarded | The delivery state of a hook notification. |
| `suppressed` | suppressed | suppressed | The delivery state of a hook notification. |

### Watchlist audience kind

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `personal` | personal | personal | Who a shared watchlist reaches. |
| `everyone` | everyone | everyone | Who a shared watchlist reaches. |
| `some` | some | some | Who a shared watchlist reaches. |

### Announcement severity

| Machine value | Česky | English | Meaning |
|---|---|---|---|
| `info` | Informace | Information | How prominently an announcement is shown. |
| `warning` | Varování | Warning | How prominently an announcement is shown. |
| `outage` | Odstávka | Outage | How prominently an announcement is shown. |
<!-- /generated:values -->
