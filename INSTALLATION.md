# Installing VERA

How to bring up VERA for a library: what you install, how to run it with Helm on Kubernetes or
with Docker Compose on one server, and how to set it up afterwards, from the first login to the
first proposal. Chapters 1–6 are about the stack; chapters 7–9 about VERA itself; 10–12 about
keeping it running.

## The quick way: the deployment wizard

Build `dist/deploy-wizard.html` with `make deploy-wizard`, or download `deploy-wizard.html` from the release page. It runs offline and produces a seed and deployment files.

1. [What you install](#1-what-you-install)
2. [Before you start](#2-before-you-start)
3. [With Helm](#3-with-helm)
4. [With Docker Compose](#4-with-docker-compose)
5. [Bare metal](#5-bare-metal)
6. [Check the installation](#6-check-the-installation)
7. [The first login](#7-the-first-login)
8. [Setting VERA up](#8-setting-vera-up)
9. [People and roles](#9-people-and-roles)
10. [Observability](#10-observability)
11. [Upgrading](#11-upgrading)
12. [Backing up](#12-backing-up)

## 1. What you install

| Part | What it does |
|---|---|
| PostgreSQL 18 | everything VERA keeps |
| the API | the client's API; on an empty database, the installation |
| the worker | the background jobs: plugin runs, catalog mirrors, mail, hooks |
| the web server | the client, `/api` passed to the API, `/otel` to the collector |
| observability, optional | ClickHouse, the OpenTelemetry collector, HyperDX and its MongoDB |

The API and the worker are one image, `vera-backend`, started with `VERA_ROLE=api` or
`VERA_ROLE=worker`; a third start, `VERA_ROLE=migrate`, migrates the database and exits. The web
server is the image `vera-frontend`.

Pick one way to run them:

| | Helm | Docker Compose |
|---|---|---|
| Runs on | Kubernetes | one server with Docker |
| PostgreSQL | CloudNativePG, with replicas | one container |
| TLS | your ingress controller | your reverse proxy |
| Used by | the Moravian Library | a library with one server |

Both run the same images and install the same way.

## 2. Before you start

### Images

There is no public registry yet. Build the images from a checkout of the release you install:

```sh
git checkout v1.0.0
make images                  # vera-backend:<VERSION> and vera-frontend:<VERSION>
```

You need Docker, Bun and a JDK 25. Push both images to a registry your servers can pull from:

```sh
docker tag vera-backend:1.0.0 registry.library.example/vera-backend:1.0.0
docker push registry.library.example/vera-backend:1.0.0
# the same for vera-frontend
```

### Plugin signing

Images trust the certificate of the key used to sign their shipped plugins. MZK's certificate is
`deploy/certificates/vera-plugins.pem`. `VERA_PLUGIN_TRUSTED_CERTIFICATES` (Helm:
`trustedCertificates`) adds signers beyond the image's built-in certificate.

The repository test key is refused unless `VERA_PLUGIN_ALLOW_TEST_KEY=true`; use that setting only
to try VERA out. For a build signed with your own key:

```sh
export VERA_PLUGIN_KEYSTORE=/secure/vera-plugins.p12     # a PKCS12 keystore
export VERA_PLUGIN_KEYSTORE_PASSWORD=...
export VERA_PLUGIN_KEY_ALIAS=vera-plugins
# VERA_PLUGIN_KEY_PASSWORD, when the key's password differs from the keystore's
make images
```

The resulting image trusts your certificate by itself.

Plugin developers: see [Writing a plugin](docs/develop/writing-a-plugin.md) for building and
signing an outside plugin package and giving its certificate to a deployment.

### The address and TLS

Decide the address people will open, such as `https://vera.library.example`. VERA's session
cookie is `Secure`, so browsers send it only over HTTPS (or to `localhost`): put TLS in front of
the web server.

### Secrets

| Secret | What it is |
|---|---|
| first administrator | an email and a password of 12 characters or more; the local account made on an empty database |
| database password | Compose only; CloudNativePG makes its own |
| VAPID key pair | optional, for web push (`bunx web-push generate-vapid-keys --json`) |

`openssl rand -base64 32` makes a good secret.

### The installation seed

An empty database installs from a seed in the image:
- `/app/installation.json`: the shipped plugins, the six roles, the Fallback request custody and
  the first administrator. Any library starts here;
- `/app/installation-mzk.json`: the same, plus MZK's two Aleph catalogs with their mirror
  schedules paused.

The seed runs once, on an empty database. Everything after it is set up in VERA (chapter 8).

## 3. With Helm

The chart is available from VERA's Helm repository and from this checkout for development. It
needs the CloudNativePG operator in the cluster:

```sh
helm upgrade --install cnpg cloudnative-pg --repo https://cloudnative-pg.github.io/charts \
  --namespace cnpg-system --create-namespace --wait
```

Write your values, for example `values-library.yaml`:

```yaml
vera:
  publicUrl: https://vera.library.example
  installationSeed: /app/installation.json
  image:
    pullSecrets: [registry-credentials]   # for a private registry; leave out otherwise
    backend:
      repository: registry.library.example/vera-backend
      tag: "1.0.0"
    frontend:
      repository: registry.library.example/vera-frontend
      tag: "1.0.0"
  ingress:
    enabled: true
    className: nginx
    host: vera.library.example
    tlsSecret: vera-tls
    annotations:          # added to the chart's default, proxy-body-size 32m for ingress-nginx
      cert-manager.io/cluster-issuer: letsencrypt   # if cert-manager issues the certificate
  database:
    instances: 3          # one primary, two replicas
    storage:
      size: 10Gi
      class: ""           # the cluster's default storage class
  existingSecret: vera-config
  # Optional PEM bundle for signers beyond the certificate built into these images.
  trustedCertificates: ""
  allowTestPluginKey: false

observability:
  enabled: true           # false leaves out HyperDX, ClickHouse, MongoDB and the collector
  ingestionKey: ""        # chapter 10
  clickhouse:
    user: vera
    storage: { size: 20Gi, class: "" }  # the cluster's default storage class
  mongodb:
    storage: { size: 2Gi, class: "" }   # the cluster's default storage class
  hyperdx:
    frontendUrl: https://hyperdx.library.example
    ingress:
      enabled: true
      className: nginx
      host: hyperdx.library.example
      tlsSecret: hyperdx-tls
      annotations:
        cert-manager.io/cluster-issuer: letsencrypt
```

The chart validates secret values with `values.schema.json`. To supply a seed as a file, use `--set-file vera.installationSeedFile=my-library.json`; the chart mounts it into the API pod.

The secret `vera-config` holds the keys `VERA_FIRST_ADMIN_EMAIL`, `VERA_FIRST_ADMIN_PASSWORD`,
`VERA_PUSH_VAPID_PUBLIC_KEY`, `VERA_PUSH_VAPID_PRIVATE_KEY` and
`VERA_PUSH_SUBJECT` (the last three may be empty), optionally `VERA_OTEL_KEY`, and
`VERA_CLICKHOUSE_PASSWORD` (at least 16 characters when observability is enabled):

When installation is enabled, VERA refuses to start if a required secret is missing or too weak and names its environment variable.

```sh
kubectl create namespace vera
kubectl -n vera create secret generic vera-config \
  --from-literal=VERA_FIRST_ADMIN_EMAIL=admin@library.example \
  --from-literal=VERA_FIRST_ADMIN_PASSWORD="$(openssl rand -base64 18)" \
  --from-literal=VERA_PUSH_VAPID_PUBLIC_KEY= \
  --from-literal=VERA_PUSH_VAPID_PRIVATE_KEY= \
  --from-literal=VERA_PUSH_SUBJECT= \
  --from-literal=VERA_CLICKHOUSE_PASSWORD="$(openssl rand -base64 24)"
```

The pods read the secret at start. The chart restarts them when it renders the secret itself
(`checksum/secret`). With `existingSecret` (SOPS, sealed secrets, or a secret created by hand), a
secret change does not restart pods; restart them explicitly. Under Argo CD, the secret changes
only once the application has synced. Without `existingSecret`, the chart makes the secret from
`vera.secret.*` in your values; keep that file private then.

```sh
kubectl -n <namespace> rollout restart deploy/<release>-frontend deploy/<release>-api deploy/<release>-worker
```

Install a released chart:

```sh
helm repo add vera https://moravianlibrary.github.io/vera/charts
helm repo update
helm upgrade --install vera vera/vera --version <VERSION> -f values-library.yaml \
  --namespace vera --wait --timeout 15m
```

For development from a checkout, install the chart source instead:

```sh
helm upgrade --install vera deploy/helm/vera -f values-library.yaml \
  --namespace vera --wait --timeout 15m
```

Each API and worker pod migrates the database in an init container before it starts; Liquibase's
lock lets one at a time do it. `vera.replicas.api` and `vera.replicas.worker` scale them.

`make deploy-local` installs the same chart into a local k3d cluster with a Keycloak and a Mailpit,
to try it, on http://localhost:8400.

## 4. With Docker Compose

The Compose project is [`deploy/compose`](deploy/compose):

```sh
cd deploy/compose
cp .env.example .env
```

Fill in `.env`:

| Setting | What it is |
|---|---|
| `VERA_TAG` | the images' tag, or `VERA_BACKEND_IMAGE` and `VERA_FRONTEND_IMAGE` as whole names |
| `VERA_PUBLIC_URL` | the address people open, as your proxy serves it |
| `VERA_BIND`, `VERA_PORT` | where the web server listens for your proxy (default `127.0.0.1:8500`) |
| `VERA_INSTALLATION_SEED` | the seed (section 2) |
| `VERA_FIRST_ADMIN_EMAIL`, `VERA_FIRST_ADMIN_PASSWORD` | the first administrator |
| `VERA_DB_PASSWORD` | secrets |
| `VERA_PUSH_VAPID_PUBLIC_KEY`, `VERA_PUSH_VAPID_PRIVATE_KEY` | optional, for web push |
| `VERA_PLUGIN_TRUSTED_CERTIFICATES` | optional extra signers; put a PEM bundle in `certificates/plugins.pem` |
| `VERA_PLUGIN_ALLOW_TEST_KEY` | `true` only when trying VERA out with packages signed by the public test key |

Start:

```sh
docker compose up -d --wait
```

PostgreSQL starts, `migrate` migrates the database and exits, then the API and the worker start,
and the web server once the API answers. `docker compose ps` should show `api` *healthy* and
`migrate` exited with 0.

Point your reverse proxy at `VERA_BIND:VERA_PORT`, with TLS, for the address in
`VERA_PUBLIC_URL`.

`make compose-up` runs the same on one machine to try it, with MZK's seed, a Keycloak and a
Mailpit: [`deploy/compose/README.md`](deploy/compose/README.md).

## 5. Bare metal

The release tarball `dist/vera-<VERSION>.tar.gz` contains the runnable jar, signed plugin packages, runtime contract, both shipped seeds, OpenTelemetry agent files, the built client and `deploy/bare-metal/`. Install its contents under `/opt/vera`; the jar is `/opt/vera/vera.jar`, the client is `/opt/vera/client`, and the launcher is `/opt/vera/bin/vera`.

Install Java 25, PostgreSQL and nginx. Create a `vera` system user and database. Copy `deploy/bare-metal/vera.env.example` to `/etc/vera/vera.env`, set the database connection, public URL, seed path, administrator and trust bundle, and fill the empty secrets. Keep the file private. The systemd units run the same jar as `api`, `worker` and one-shot `migrate`; enable `vera-migrate.service` before the API and worker. Install `nginx.conf` in your nginx configuration and use your usual TLS setup.

Start the migration, then the API and worker; follow [Check the installation](#6-check-the-installation).

## 6. Check the installation

Whatever the stack, the API's log tells what the installation did:

```sh
kubectl -n vera logs deploy/vera-api | grep -i -E 'install|error'     # Helm
docker compose logs api | grep -i -E 'install|error'                  # Compose
```

On an empty database it installs the shipped plugins, the six roles, the Fallback request
custody and the first administrator. Two messages mean the secret is wrong:
- `VERA_FIRST_ADMIN_EMAIL and VERA_FIRST_ADMIN_PASSWORD are required`: the secret is missing;
- the password must meet `password_min`: it is shorter than 12 characters.

On a database that has roles already, the installation is skipped. To install again, start from an
empty database: Helm keeps its volume across `helm uninstall`, Compose across `docker compose
down` (use `down --volumes`).

The address in `VERA_PUBLIC_URL` (Helm: `vera.publicUrl`) should show the login page.

## 7. The first login

Log in with the first administrator's email and password, through *Log in with a VERA account*.
You are *Administrator*, with the role `admin`.

The *System announcement* page lets an administrator publish a message above every page and on
the login page.

A new VERA has:
- **Overall intention**: *Celkový výstup / Overall output* begins counting on the installation date.
- **Document properties**: predefined *Pages*, *Material type*, *Shelf mark* and *Title*. They can be edited but not deleted.
- **Plugins**: five instances: *Local accounts* (enabled, sign-up off; new accounts get the
  *reader* role), *Mail server* and *Mail* (both disabled), and the enabled export profiles *For
  scanning* and *Overview*;
- **User management**: you, the six roles, and the *Fallback* request custody;
- **System watchlists**: *Available to read* is visible to everyone; *Awaiting a decision*,
  *Several askers* and *Review needed* to curators and digitization curators; *Urgent, no copy*,
  *Could not be added* and *Current* to digitization curators; *Active* to project users and
  digitization curators; *My finished tasks* to people who can open Tasks; *Finished, started by
  hand*, *Failed in the last 7 days*, *Running* and *Without custody* to administrators. *Running*
  is for long tasks that are still running when VERA matches their event; short tasks may have
  finished by then. *My finished tasks* follows the viewer, so one shared watchlist covers each
  person's own runs.
  Administrators who manage system watchlists see all of them. Each person can turn notifications
  for a watchlist on or off in *Preferences → Notifications*. Browser notifications also require
  `VERA_PUSH_VAPID_PUBLIC_KEY`, `VERA_PUSH_VAPID_PRIVATE_KEY` and `VERA_PUSH_SUBJECT`: generate
  the key pair with `bunx web-push generate-vapid-keys --json`, set the subject to a `mailto:`
  address, and never change the keys after people subscribe;
  *Send a test notification* in Preferences → Notifications checks that a registered browser
  subscription reaches the push service and can display a notification;
- no categories, projects, documents or schedules (MZK's seed adds the two Aleph catalogs and
  their paused schedules).

## 8. Setting VERA up

The order below follows what each step needs from the one before. Everything is on *Plugins*
unless it says otherwise: there you create an **instance** of an implementation, fill in its
configuration, and enable it. A secret field, once saved, is never shown again; leaving it blank
on a later edit keeps its value.

### 7.1 Mail

VERA sends its mail through a Delivery channel: verification and password mails, hooks,
watchlists.

1. Edit *Mail server* (`SmtpMailer`): `host`, `port` (587 by default), `from`, `tls` (`starttls`
   by default, `tls`, or `none`), and `username` and `password` if the server asks for a login.
   `reply_to` and `timeout` are optional.
2. Enable it.
3. *Local accounts* sends its mail through the channel named in its `mail_channel`; it names *Mail
   server* already.

The editor lists available delivery channels for references, and offers only the three supported
TLS modes. The port is numeric.

### 7.2 Logins

**Local accounts** is for people without a library account. Its configuration:
- `signup`: a switch, on or off in the editor. Switch it on to let anyone create an account;
  each is verified by email (7.1 first). Off leaves accounts to administrators;
- `password_min`: the shortest password, 12 by default.

**Your library's login** is an `OidcIdentity` instance, for any OpenID Connect provider (Keycloak,
Azure AD, Google):

1. In VERA, create an instance of *OIDC identity*: `issuer` (such as
   `https://sso.library.example/realms/library`), `client`, `client_secret`; `scopes` defaults to
   `openid email profile`, `groups_claim` to `groups`. Its drawer shows the callback address to
   copy.
2. At the provider, make a confidential client with the authorization code flow and give it the
   callback address shown on the instance as its redirect URI.
3. In its settings:
   - the **label** on the login page, such as *Log in with library account*, and its **order**;
   - the **user id claim**, a claim that never changes for a person (`sub`, or
     `preferred_username` when usernames are never reused);
   - a **default role** for first logins, or none: people with no role see *You have no access
     yet* until you give them one;
   - **mappings**: a provider group gives a role, written `group <name>` (for example
     `group library-curators -> curator`). Mappings are applied at every login;
   - **match by email**: links a first login to an existing person with the same email. Turn it on
     only if the provider verifies emails.
4. Enable it. It appears on the login page.

The last enabled login cannot be disabled, so nobody is locked out.

### 7.3 The catalog

VERA reads documents from the library catalog through a Catalog adapter. VERA ships one for Aleph,
`AlephOaiCatalogAdapter`. Another library system needs its own adapter: the
[plugin API](docs/reference/integrations/plugin-api.md) says how to write one.

1. Create one instance per Aleph base:
   - `oai_url`: the OAI-PMH endpoint, such as `https://aleph.library.example/OAI`;
   - `base`: the Aleph base, such as `ABC01`;
   - `set`: the OAI set to mirror, by default the base's full set (`ABC01-VDK`);
   - `opac_url`: optional, to resolve links people paste from the catalog;
   - `timeout`: optional.
2. Enable it.
3. On *Schedules*, create a schedule for the instance, such as every hour, with *skip* when a run
   is still going.

The adapter has no search of its own: VERA searches a **mirror** of the catalog that the schedule
keeps. The first run reads the whole set and can take about a day for a large catalog; later runs
read only what changed. Watch it on *Tasks*. Until the first run is done, search finds only what
it has read so far.

Each mirrored record uses about 2.3 kB before its source MARCXML; the additional source size varies
by record (measured with PostgreSQL `pg_column_size`). On *Plugins*, choose *Re-read the mirror…*
after changing extraction logic. It reparses stored records without contacting Aleph; rows without
a stored source are skipped until the next catalog sync.

With MZK's seed the two instances exist and their schedules are paused: resume them on
*Schedules*.

MZK's seed also installs `KrameriusLink` (*Kramerius MZK — odkazy*) and
`KrameriusPublicationDetector` (*Kramerius MZK — zveřejnění*). The detector checks daily at 02:00,
skips an overlapping run and ships paused; resume its schedule once documents have been digitized.
The link and detector both use `https://digitalniknihovna.cz/mzk`, and the detector searches
`https://api.kramerius.mzk.cz`.

### 7.4 Registries and validation

- **Kramerius** (`KrameriusRegistry`): one instance per Kramerius to check whether a document is
  digitized already: `api_url` (the Kramerius API) and `client_url` (its viewer, for links).
- **RDCZ** (`RdczRegistry`): MZK's enabled instance checks the public Czech digitization registry
  by ČNB, ISBN/ISSN, barcode and record id; its results keep the RDCZ state and link to the public
  record page.
- **MARC comparator** (`MarcComparator`): a client of the separate MARC comparator application,
  which compares records with SKC and ČNB: `api_url`, `email`, `password`; `base_map`,
  `poor_below`, `wait` and `poll` are optional.

Each runs on its triggers (on proposal, on ingest, on schedule); add a schedule on *Schedules* for
the regular rechecks.

### 7.5 Categories and custody

Categories are the lines of work: the tree everything approved is sorted into, and what plans and
mixes divide.

1. On *Categories*, build the tree. Documents sit only on leaves; a leaf with documents is
   *refined* rather than given a child.
2. On each category, grant **category custody** to the people or groups who look after it.
   Custody of a category covers everything below it.
3. On *User management*, make **groups** for teams (*Periodicals Curators*), and **request
   custodies** for who decides which proposals.
4. On *Plugins*, add **Custody** rules (`JqCustody`): each instance is a jq condition over the
   request and document (`expr`) and one request custody it places matching proposals in. Pick a
   listed field to insert its path, then use *Try* with a document id to check the expression.
   For example `.request.projectName == "Kramářské písně"`.
5. Give the **Fallback** custody members. It holds every proposal no rule placed; with no members,
   only administrators see those.

### 7.6 Classification and properties

- **Material type** (`MaterialType`): suggests a category from the document type: `table` maps
  document types (suggested from types VERA has seen) to categories from *Categories*.
- **Properties**: page count, material type, shelf mark and title are built in. Define more on
  *Properties* (a number, text, date, yes/no, or one of a set), about the document or about one
  attempt, public or staff-only.
- **Size from the shelf mark** (`ShelfMarkToSize`): define a `size` property first, one of a set
  such as `A5, A4, A3, A2, folio`. Then `table` maps shelf mark prefixes to allowed size values;
  the longest matching prefix wins. `tier` is numeric.

### 7.7 Planning

- **List generator** (`PriorityThenMix`): **Overfill** says how many pages over a share's goal
  weigh as much as one page short: 1 takes whatever comes closest, 0 never goes over, and 100
  fills up rather than stop short. Lists come out by priority, then by the oldest ask. One
  instance is enough.
- On *Category mixes*, give categories their shares; on *Intentions*, plan the output; lists are
  generated from them on *Digitization Lists*.

### Export profiles

The shipped CSV and XLSX profiles use a **Columns** table. Choose each field from VERA's export
catalog and enter an optional heading; an empty heading uses the field label. **Sort by** is an
optional export field. Unknown fields are refused when the profile is saved.

| Field | Meaning |
|---|---|
| `document.unit` | The volume or issue on the document, when it has one. |
| `document.barcode` | The unit's barcode, from the document or its catalog mirror when unambiguous. |

### 7.8 Messages, hooks and entry links

- **Mail** (`MailtoMessage`): lets curators write to askers from their own mail program;
  **Copy sender** is a switch to send the sender a copy. Enable it.
- **Hooks**: on *Hooks*, send events to a Delivery channel, such as mailing the askers when their
  document is published. Each hook can offer people a preference to switch it off.
- **Entry links** (`EntryLink`): one instance per outside portal that links into VERA to propose
  a document; `allowed_origins` lists the portal's origins.

### 7.9 Background work

*Tasks* lists every run; finished runs are kept 90 days, failed ones 365. *Schedules* pauses and
resumes the regular ones, each pause with a reason.

## 9. People and roles

Six roles ship; edit them on *User management*, or make your own:

| Role | For |
|---|---|
| Reader (`reader`) | proposes and follows their own requests (10 per batch, 100 a day) |
| Staff (`staff`) | library staff: the reader's grants with 300 a day |
| Project user (`project-user`) | starts projects and runs the ones they manage |
| Curator (`curator`) | decides proposals in their request custody; validates, classifies and publishes in their category custody |
| Digitization curator (`dig-curator`) | plans the work: lists, intentions, projects |
| Administrator (`admin`) | everything |

People appear at their first login. A role comes from the login's default role or mappings
(*mapped*), or from an administrator (*by hand*); *User management* shows which. There you also:
- give roles and groups to people listed as having no access yet;
- make local accounts for people without a library account;
- link a second login to an existing person;
- suspend someone.

At least one person always keeps the right to manage access.

## 10. Observability

With observability on, the API and the worker send traces, logs and metrics to the collector, and
the browser sends its page views, actions, errors (with the reference the user sees), slow answers
and web vitals to `/otel` on VERA's own address, which the web server passes on. The web server sends every request to *Access* as a log; traces are sampled by
`observability.traceSampleRatio` in Helm or `VERA_OTEL_SAMPLE_RATIO` in Compose and bare metal
(default `0.1`; set `1` to keep every trace). Idle polling and health probes make no traces. The
browser's page views and actions used for *Client usage*, errors and web vitals are always kept, as
is the audit trail (*Audit*). Access records are kept 90 days; application and trace records 30
days; the audit trail for ever, and the client's page views and actions 13 months.

- **Helm**: `observability.enabled: true` (the default). Reach HyperDX at its configured ingress,
  or use `kubectl -n vera port-forward svc/vera-hyperdx 8080`:

  ```yaml
  hyperdx:
    frontendUrl: https://hyperdx.library.example
    ingress:
      enabled: true
      className: nginx
      host: hyperdx.library.example
      tlsSecret: hyperdx-tls
      annotations:
        cert-manager.io/cluster-issuer: letsencrypt
  ```

  Create HyperDX's first user (below) as soon as it is reachable: until then, anyone who opens it
  can.
- **Compose**: in `.env`, `COMPOSE_PROFILES=observability`,
  `VERA_OTEL_ENDPOINT=http://otel-collector:4318`, `VERA_OTEL_UPSTREAM=http://otel-collector:4318`,
  `VERA_OTEL_ACCESS=web-otel:4317` and a `CLICKHOUSE_PASSWORD`. HyperDX listens on `HYPERDX_BIND:HYPERDX_PORT`
  (default `127.0.0.1:8350`).

HyperDX accepts nothing until it has its first user, and then asks for its ingestion key:

1. open HyperDX and create its first user; that account is HyperDX's own, not VERA's;
2. copy the ingestion API key from HyperDX's *Team Settings*;
3. give it to VERA: Helm `observability.ingestionKey` (or `VERA_OTEL_KEY` in the existing
   secret), Compose `VERA_OTEL_KEY` in `.env`;
4. upgrade the release, or `docker compose up -d --wait`. If the observability key is in an
   existing secret, restart the pods after it changes (and after Argo CD has synced it):

```sh
kubectl -n <namespace> rollout restart deploy/<release>-frontend deploy/<release>-api deploy/<release>-worker
```

The key is added by the web server and never reaches the browser.

HyperDX lists the *Access* log source for every web request and the *Audit* source for the audit trail.

VERA ships three dashboards for the audit trail in `deploy/observability/dashboards/`: access
changes, plugin instances, and projects with their requests. In HyperDX open *Dashboards*, then
*Import*, and drop a file; its tiles find the *Audit* source by name.

## 11. Upgrading

VERA 1.0.0 starts from a new database schema. A database made by a release candidate is not
upgraded; install afresh and load your data again.

Read the [changelog](CHANGELOG.md) first, and back up (chapter 12). Then build or pull the new
images and:
- **Helm**: set the new `tag`s and `helm upgrade` with the same values;
- **Compose**: set the new `VERA_TAG` and `docker compose up -d --wait`.

The database is migrated before the new API and worker start.

## 12. Backing up

Everything VERA needs to run is in PostgreSQL. With observability on, ClickHouse's `vera_audit`
table is the audit trail, kept for ever: back up its volume too if you must keep that history.
The rest of HyperDX's data can be lost without harm.

- **Helm**: CloudNativePG keeps replicas, not backups. Configure its backups to object storage (the
  `Cluster`'s `backup` section, see the CloudNativePG documentation), or dump the database:

  ```sh
  kubectl -n vera exec vera-postgres-1 -- pg_dump -Fc vera > vera-$(date +%F).dump
  ```

- **Compose**:

  ```sh
  docker compose exec -T postgres pg_dump -U vera -Fc vera > vera-$(date +%F).dump
  ```

  and back into an empty database:

  ```sh
  docker compose up -d postgres
  docker compose exec -T postgres pg_restore -U vera -d vera --clean --if-exists < vera-2026-12-01.dump
  docker compose up -d --wait
  ```

Keep the secrets and the trusted certificates with the backups.

MZK also ships the enabled *Nelze digitalizovat (996 $p)* restriction for catalog bases MZK01 and MZK03. It forbids digitization when a holding note contains *nelze digi*.
