# VERA with Docker Compose

What this Compose project starts, and how to try it on one machine. Installing it on a server,
setting VERA up, observability, upgrades and backups are in [INSTALLATION.md](../../INSTALLATION.md),
for Compose and Helm alike.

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

It needs Docker with Compose v2, about 2 GB of memory, and 2 GB more with `observability`.

## Try it on one machine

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
as `VERA_OTEL_KEY` ([INSTALLATION.md, chapter 9](../../INSTALLATION.md#9-observability)), then run `make compose-up OBS=1` again.

The `local-instances` service makes the *MZK Keycloak (local)* login and points the Mail server at
Mailpit. *Log in with MZK account* then takes `staff` / `staff-password`, `curator` /
`curator-password` or `digitizer` / `digitization-password`. It does not clash with the dev stack
(5173, 8081, 5433) or the k3d cluster (8400).

`make compose-down` stops it and keeps the data; `make compose-delete` deletes the volumes too, so
the next `make compose-up` installs from scratch.

## Chaos scenarios

`make chaos` builds the images, starts the local seed with Toxiproxy and a stand-in Aleph OAI
server backed by `backend/plugins/recorded/aleph-sync/`, runs the scenarios, and stops the stack.
Run one experiment with `make chaos CHAOS_SCENARIO=db-down` (also accepted as
`make chaos SCENARIO=db-down`). The `collector-down` scenario needs observability:
`make chaos CHAOS_SCENARIO=collector-down CHAOS_OBS=1`. Results go to the dated, gitignored
`tools/chaos/out/` directory. The first runs record observations so operators can decide which
behaviour needs follow-up.

For a custom library seed, place `my-library.json` beside `compose.yaml`, uncomment the API volume
line in `compose.yaml`, and set `VERA_INSTALLATION_SEED=/app/seeds/my-library.json` in `.env`.
