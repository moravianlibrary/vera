# VERA with Docker Compose

How to run VERA on one server with Docker Compose: what it starts, how to install it, how to log in
the first time, how to watch it, upgrade it and back it up.

The Moravian Library runs VERA with the Helm chart in [`deploy/helm/vera`](../helm/vera). Compose
runs the same images and the same installation, without Kubernetes, for a library that has one
server and Docker on it.

| Service | What it is |
|---|---|
| `postgres` | PostgreSQL 18, on the volume `postgres` |
| `migrate` | migrates the database, then exits |
| `api` | the API, and on an empty database the installation |
| `worker` | the background jobs: plugin runs, catalog mirrors, mail |
| `frontend` | the web server: the client, `/api` passed to the API, `/otel` to the collector |

Two profiles add the rest:

| Profile | Services | For |
|---|---|---|
| `observability` | `clickhouse`, `otel-collector`, `hyperdx`, `mongodb` | traces, logs, metrics and the browser's telemetry in HyperDX |
| `local` | `keycloak`, `mailpit`, `local-instances` | trying VERA on one machine with an MZK-style login and a mailbox; never on a server |

## 1. Before you start

- Docker with Compose v2 (`docker compose version`).
- About 2 GB of memory for VERA, and 2 GB more with `observability` (ClickHouse alone takes most of
  it).
- The images `vera-backend` and `vera-frontend`. From a checkout of this repository, `make images`
  builds them, tagged with the version in `VERSION`.
- A reverse proxy with TLS in front of the server: the web server speaks plain HTTP, and VERA's
  session cookie is `Secure`, so browsers only send it over HTTPS (or to `localhost`).

## 2. Configure

```sh
cd deploy/compose
cp .env.example .env
```

Fill in `.env`:

| Setting | What it is |
|---|---|
| `VERA_TAG` | the images' tag, or set `VERA_BACKEND_IMAGE` and `VERA_FRONTEND_IMAGE` to whole names |
| `VERA_PUBLIC_URL` | the address people open, as your proxy serves it, such as `https://vera.library.example` |
| `VERA_BIND`, `VERA_PORT` | where the web server listens for your proxy (default `127.0.0.1:8500`) |
| `VERA_INSTALLATION_SEED` | the seed an empty database installs from; `/app/installation.json` is the general one |
| `VERA_FIRST_ADMIN_EMAIL`, `VERA_FIRST_ADMIN_PASSWORD` | the first administrator's local account; the password needs 12 characters or more |
| `VERA_DB_PASSWORD`, `VERA_WATCHLIST_LINK_KEY` | secrets; `openssl rand -base64 32` makes one |
| `VERA_PUSH_VAPID_PUBLIC_KEY`, `VERA_PUSH_VAPID_PRIVATE_KEY` | optional, for web push |
| `VERA_PLUGIN_TRUSTED_CERTIFICATES` | the PEM bundle plugin packages must be signed with, in `./certificates` |

**Plugin certificates.** VERA loads only plugin packages signed by a certificate it trusts, the
shipped ones included. Put the certificate of the key the packages were signed with into
`certificates/plugins.pem`. Images built with `make images` sign them with the repository's test
key unless the build was given another; its certificate is
`backend/testing/src/main/resources/test-plugin-cert.pem`.

## 3. Start

```sh
docker compose up -d --wait
```

PostgreSQL starts, `migrate` migrates the database and exits, then the API and the worker start.
On an empty database the API installs the shipped plugins, the six roles, the Fallback request
custody and the first administrator, from `VERA_INSTALLATION_SEED`. The web server starts once
the API answers.

Check it:
- `docker compose ps`: `postgres`, `api`, `worker` and `frontend` are running, `api` is
  *healthy*, `migrate` has exited with 0;
- `docker compose logs api | grep -i -E 'install|error'` shows the installation;
- the address in `VERA_PUBLIC_URL` shows the login page.

## 4. First login

Log in with the first administrator's email and password. You are *Administrator*. A new
installation has the shipped plugins (Plugins), you alone in Access, and no projects or
documents. Connect your library's catalog, logins and mail under Plugins.

## 5. Observability

Turn the profile on and point VERA's parts at the collector, in `.env`:

```sh
COMPOSE_PROFILES=observability
VERA_OTEL_ENDPOINT=http://otel-collector:4318
VERA_OTEL_UPSTREAM=http://otel-collector:4318
CLICKHOUSE_PASSWORD=...      # a secret, set before the first start
```

and `docker compose up -d --wait` again. HyperDX accepts nothing yet: the collector opens its
receivers once HyperDX has its first user, and then asks for the team's ingestion key. So:

1. open HyperDX on `HYPERDX_URL` (default http://localhost:8350, listening on `127.0.0.1`; reach it
   through your proxy or an SSH tunnel) and create its first user. That account is HyperDX's own,
   separate from VERA's;
2. copy the ingestion API key from HyperDX's Team Settings into `.env` as `VERA_OTEL_KEY`;
3. `docker compose up -d --wait` once more.

Then:
- the API and the worker send their traces, logs and metrics to the collector
  (`VERA_OTEL_ENDPOINT`);
- the browser sends its page views, acts, errors with the crash reference, slow answers and web
  vitals to `/otel` on VERA's own address, and the web server passes them to the collector
  (`VERA_OTEL_UPSTREAM`) with the key. The browser needs no other address, no CORS and never sees
  the key; without `VERA_OTEL_UPSTREAM` it records nothing;
- a click and the API's work behind it are one trace.

HyperDX's sources (Logs, Traces, Metrics, Sessions) are set up already.

Traces, logs and metrics are kept 30 days. ClickHouse's volume grows with use; watch it.

## 6. Upgrade

Set the new `VERA_TAG` (or image names) and run `docker compose up -d --wait`. `migrate` brings the
database to the new version before the API and the worker start. Read the release notes first,
and back up (section 7).

## 7. Back up

Everything VERA keeps is in PostgreSQL:

```sh
docker compose exec -T postgres pg_dump -U vera -Fc vera > vera-$(date +%F).dump
```

and back to an empty database:

```sh
docker compose up -d postgres
docker compose exec -T postgres pg_restore -U vera -d vera --clean --if-exists < vera-2026-12-01.dump
docker compose up -d --wait
```

Keep `.env` and `certificates/` with the backups: without `VERA_WATCHLIST_LINK_KEY` the links
already sent stop working. HyperDX's data (ClickHouse, MongoDB) can be lost without harm.

## 8. Try it on one machine

From the repository's root:

```sh
make compose-up            # or: make compose-up OBS=1
```

It builds the images, writes `deploy/compose/.env` with random secrets the first time, trusts the
test key's certificate, and starts VERA with the `local` profile and MZK's seed
(`/app/installation-mzk.json`). It ends by printing the first administrator's login.

| What | Where |
|---|---|
| VERA | http://localhost:8500 |
| Keycloak (realm `mzk`) | http://keycloak.localhost:8580 |
| Mailpit | http://localhost:8525 |
| HyperDX (with `OBS=1`) | http://localhost:8350 |

With `OBS=1`, create HyperDX's first user and put its ingestion key into `deploy/compose/.env`
as `VERA_OTEL_KEY` (section 5), then run `make compose-up OBS=1` again.

The `local-instances` service makes the *MZK Keycloak (local)* login and points the Mail server at
Mailpit. *Log in with MZK account* then takes `staff` / `staff-password`, `curator` /
`curator-password` or `digitizer` / `digitization-password`. It does not clash with the dev stack
(5173, 8081, 5433) or the k3d cluster (8400).

`make compose-down` stops it and keeps the data; `make compose-delete` deletes the volumes too, so
the next `make compose-up` installs from scratch.
