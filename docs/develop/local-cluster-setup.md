# A new VERA in the local cluster

How to install VERA from scratch into the local k3d cluster with Helm, what to check after each
step, how to log in the first time, and which real MZK01 records to try it on.

This is VERA as production runs it: the `app` image (not the testing backend), PostgreSQL run by
CloudNativePG, the real plugins, and an empty database that installs itself from
`seeds/installation-mzk.json` (the shipped `installation.json` plus MZK's two Aleph catalogs;
`values-local.yaml` picks it through `vera.installationSeed`). Beside it run a local Keycloak (the "MZK account" login) and Mailpit
(where its mail goes). It does not clash with the dev stack (5173, 8081, 5433).

| What | Where |
|---|---|
| VERA | http://localhost:8400 |
| Keycloak (realm `mzk`) | http://keycloak.localhost:8480 |
| Mailpit | http://localhost:8025 |
| HyperDX (only with `OBS=1`) | http://localhost:8300 |

Use `localhost`, not `127.0.0.1`: the session cookie is `Secure`, and browsers only accept that
over plain HTTP on `localhost`.

## 0. Before you start

- Docker running, and `k3d`, `kubectl`, `helm` on the path.
- About 4 GB of free memory; 6 GB or more with `OBS=1` (ClickHouse alone takes about 2 GB).
- Ports 8400, 8480, 8025 (and 8300, 4317, 4318) free.

## 1. Start clean

Skip this the first time. To start again from an empty database:

```sh
make obs-cluster-delete      # deletes the k3d cluster `vera` and every volume in it
rm -f .deploy-local.env      # optional: forget the first administrator's password and the link key
```

`make deploy-local-down` alone is **not** a scratch install: it uninstalls the release but keeps
the database volume. The next install then finds roles in the database and skips the installation.

## 2. Install

```sh
make deploy-local            # or: make deploy-local OBS=1
```

In order, it:
1. creates the k3d cluster `vera` if it is missing (`make obs-cluster`);
2. builds the `vera-backend` and `vera-frontend` images (the jar, the plugin packages,
   `installation.json`, `installation-mzk.json`) and imports them into the cluster;
3. writes `.deploy-local.env` the first time: the first administrator's email
   (`admin@vera.localhost`), a random password and the watchlist link key;
4. installs the CloudNativePG operator (namespace `cnpg-system`);
5. installs the chart `deploy/helm/vera` with `values-local.yaml` into the namespace `vera`, and
   waits for it (up to 15 minutes);
6. restarts CoreDNS, so pods resolve `keycloak.localhost` to the Keycloak service.

It ends by printing the administrator's login and the Keycloak accounts. They are also in
`.deploy-local.env`:

```sh
cat .deploy-local.env
```

## 3. Check it, in this order

Each check depends on the one before it. All of them use the context `k3d-vera`:

```sh
alias kv='kubectl --context k3d-vera -n vera'
```

1. **The cluster is up.**
   `k3d cluster list` shows `vera` with 1/1 servers.
2. **The database is ready.**
   `kv get clusters.postgresql.cnpg.io` shows `vera-postgres` with status
   *Cluster in healthy state*. Until it is, the API cannot start.
3. **The pods are running.**
   `kv get pods`: `vera-api-…`, `vera-worker-…`, `vera-frontend-…`, `vera-keycloak-…`,
   `vera-mailpit-…` and `vera-postgres-1` are `Running` and ready. If the API restarts, look at
   `kv logs deploy/vera-api`.
4. **The installation ran.**
   `kv logs deploy/vera-api | grep -i -E 'install|error'`. On an empty database the API
   installs the shipped plugins, the six roles (reader, staff, project-user, curator,
   dig-curator, admin), the Fallback request custody, the two MZK Aleph instances with their
   paused mirror schedules, and the first administrator. If it says
   `VERA_FIRST_ADMIN_EMAIL and VERA_FIRST_ADMIN_PASSWORD are required`, the secret is missing.
   If it says the password must meet `password_min`, the password is shorter than 12 characters.
5. **The local instances job finished.**
   `kv get jobs`: `vera-local-instances` is `Complete`. It logs in as the first administrator
   and creates the *MZK Keycloak (local)* Identity instance, then points the *Mail server*
   instance at Mailpit and enables it. If it failed, read `kv logs job/vera-local-instances`.
   Steps 7 and 8 need it.
6. **The site answers.**
   http://localhost:8400 shows the login page.
7. **Keycloak answers.**
   http://keycloak.localhost:8480/realms/mzk/.well-known/openid-configuration returns JSON.
8. **Mailpit answers.**
   http://localhost:8025 opens.

## 4. First login, as the administrator

1. Open http://localhost:8400.
2. Log in with the local account: the email and password from `.deploy-local.env`.
3. You are *Administrator* with the role `admin`.

What a fresh installation has, and lacks:
- **Plugins** (`/plugins`): the 12 shipped implementations. Instances exist for *Local
  accounts* (enabled, sign-up off), *Mail server* (enabled by the job, sending to Mailpit), *Mail*
  (disabled), *MZK Keycloak (local)* (from the job), and *MZK Aleph MZK01* and *MZK Aleph MZK03*
  (enabled; step 6).
- **Schedules** (`/schedules`): *MZK01 — catalog mirror* and *MZK03 — catalog mirror*, hourly, both
  **paused**. Nothing is downloaded until you resume one (step 6).
- **Access** (`/access`): you, and nobody else yet.
- **Properties** (`/properties`): none defined.
- No projects, intentions or documents.

## 5. Log in with an MZK account

In a private window, open http://localhost:8400 and pick *Log in with MZK account*. Keycloak's own
login page opens:

| Keycloak user | Password | Group | VERA role it maps to |
|---|---|---|---|
| `staff` | `staff-password` | `mzk-staff` | staff |
| `curator` | `curator-password` | `mzk-curators` | curator |
| `digitizer` | `digitization-password` | `mzk-digitization` | dig-curator |

The first login creates the person in VERA. Check that they appear in **Access** with the mapped
role.

## 6. The MZK Aleph catalogs

The installation made two *Aleph OAI catalog adapter* instances, already enabled:

| Instance | `oai_url` | `base` | `set` |
|---|---|---|---|
| MZK Aleph MZK01 | `https://aleph.mzk.cz/OAI` | `MZK01` | `MZK01-VDK` |
| MZK Aleph MZK03 | `https://aleph.mzk.cz/OAI` | `MZK03` | `MZK03-VDK` |

`opac_url` is left out: it defaults to `https://vufind.mzk.cz/Record/` and is used only to pick the
sysno out of a pasted VuFind link. Each instance talks to Aleph as one session, at most 300 requests
in 5 minutes unless you set another **request limit** on its drawer.

**Without the mirror** the adapters read records one by one: a sysno as `MZK01-000000587`, a bare
`000000587`, or a pasted VuFind or Aleph link works in *Record link*, but **Catalog search finds
nothing**.

**To fill the mirror**, open **Schedules** (`/schedules`) and resume *MZK01 — catalog mirror* (and MZK03,
if you want it). The first run reads the whole `-VDK` set, 30 records a request; at the default
limit that is most of a day for MZK01. It resumes where it stopped if the pod restarts. Later runs,
hourly, fetch only what changed. The instance's drawer on **Plugins** shows how many records the
mirror holds and when it last synced; once records are there, Catalog search finds them by title,
author, ISBN, barcode or shelf mark. For a quick look you can let it run a few minutes and pause it
again.

The adapter declares the properties `title`, `page_count`, `material_type`, `shelf_mark` and
`unit_enumeration`. A fresh installation defines none, so if a proposed document shows no title
or page count, look at **Properties** first.

The pods reach `aleph.mzk.cz` through the cluster's DNS (`deploy/k3d/resolv.conf`). If a read
fails with *unavailable*, check that from a pod:

```sh
kv exec deploy/vera-api -- wget -qO- 'https://aleph.mzk.cz/OAI?verb=Identify' | head -c 300
```

## 7. Records to try

Real MZK01 records, read from the live OAI on 2026-11-25. The type is MARC leader 06–07
(`am` monograph, `as` serial, `cm` printed music, `em` map). Try them in **Documents → Propose…**,
or paste the VuFind link (`https://vufind.mzk.cz/Record/MZK01-<sysno>`).

| Sysno | Type | Title | Extent | Year | Why it is here |
|---|---|---|---|---|---|
| `000000587` | am | Svět jako vůle a představa | 175 s. | 1911 | plain old book: page count from 300 $a, one item |
| `000050381` | am | Biblické příběhy a legendy ze zemí východních | 41 s. | 1888 | short old book, `PK-I-` shelf mark |
| `000001270` | am | Grammaire du Tchingané … | 384 s. | 1908 | foreign-language old book |
| `000000535` | am | Brno: Chraňme naše krásné město … | [12] listů | [1914] | leaves, not pages; two items |
| `000000822` | am | Beiträge für Gewerbe, Handel und geselliges Leben in Böhmen | — | 1846 | no 300 $a; shares title and shelf mark with `000000823` and `000000824` (same work, three records) |
| `000250305` | am | Sacrorum conciliorum nova, et amplissima collectio | — | 1759 | a volume of a multi-volume work (shelf mark `…,2`), no extent |
| `000000720` | as | Bach-Jahrbuch | svazky | [1904]– | serial with 18 items |
| `000067431` | as | Inženýrská mechanika / Engineering Mechanics | svazků | [1995]– | serial, 38 items, has an 856 link |
| `001200000` | as | Za socialistický stát | sv. | 1951– | serial, `TK-Č-` shelf mark |
| `000586531` | am | Žákovské pokusy z přírodozpytu | 127 s. | 1931 | already digitized (EOD set, 856 link): should look like a duplicate |
| `000269891` | cm | Grande Sérénade pour Fluite et Guitarre, Oeuv. 17 | 2 hlasy | [1820?] | printed music, already digitized |
| `000376827` | cm | Der Schauspieldirector … Clavierauszug | 14 s. | [ca 1800] | printed music, not digitized |
| `000000365` | em | Amsterdam: plán středu města | 1 list, 46 × 60 cm | 1993 | map, one sheet, has an ISBN |
| `001700000` | am | Outsider | 351 stran | 2019 | modern, in copyright, ISBN 978-80-7617-574-7 |
| `001600000` | am | Dětství v totalitách | 190 stran | 2017 | modern, in copyright |
| `000900000` | am | Vyrábíme mýdla | 48 s. | 2008 | modern, short |
| `999999999` | — | — | — | — | does not exist: the adapter should refuse with *not found* |

More come from the OAI sets, for example ready to digitize (`EOD-READY`), already digitized
(`EOD-DIGITIZED`) or maps (`MZK01-MAPY`):

```sh
curl -s 'https://aleph.mzk.cz/OAI?verb=ListIdentifiers&metadataPrefix=marc21&set=EOD-READY' \
  | grep -oE 'MZK01-[0-9]{9}' | head
```

## 8. Taking it down

```sh
make deploy-local-down       # uninstall VERA; the cluster and the database volume stay
make obs-cluster-delete      # delete the cluster and everything in it (back to step 1)
```
