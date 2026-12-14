# VERA

VERA helps a library decide **what to digitize next**, and keeps track of why. Readers, staff and
projects propose documents from the library catalog. Curators decide on the proposals. Planners
shape the work by category and turn it into lists for the scanners. VERA then follows each document
until it is published in Kramerius. It reads the catalog, checks records and registries such as
Kramerius, the Czech digitization registry (RDCZ) and the union catalog, and flags what stands in
the way before a document goes to scanning.

Developed at the Moravian Library in Brno (MZK), which runs it. The catalog, logins, registries,
checks and notifications are signed plugins on a versioned plugin API, so another library can
connect its own. The interface is in Czech and English and works on a phone.

**[User guide](https://moravianlibrary.github.io/vera/)** (Czech and English): using VERA,
administering it, and its place in a digitization line.

## Try it with Docker Compose

```sh
make images                      # build the backend and frontend images
cd deploy/compose
cp .env.example .env             # set VERA_TAG, the address, the first administrator, the passwords
docker compose up -d --wait
```

Images built this way sign their plugins with the public test key, so for a trial also set
`VERA_PLUGIN_ALLOW_TEST_KEY=true` in `.env`; a release build is signed with the library's key.
VERA then answers on the address and port set in `.env`. Log in with the first administrator's
email and password. [INSTALLATION.md](INSTALLATION.md) covers production installs with Helm,
Docker Compose or bare metal, and setting VERA up.

## Develop

You need Docker, Bun and a JDK 25.

```sh
make frontend-install            # dependencies of the frontend and the shared packages
make backend-db backend-bg       # PostgreSQL 18 and the backend with test data
make dev-frontend                # http://localhost:5173 against the backend
make dev-frontend API_MODE=mock  # or against the in-browser mock, with no backend
```

`make check` and `make test` run the checks and tests; `make help` lists every task.
[docs/](docs/README.md) holds the specification: the [reference](docs/reference/README.md) states
every rule once, the [decisions](docs/decisions/README.md) explain the larger choices, and
[docs/develop](docs/develop/) covers the backend, writing a plugin and releasing.

| Part | Built with |
|---|---|
| `backend/` | Java 25, Spring Boot 4, jOOQ, Liquibase, PostgreSQL 18; one image runs as the API or the worker |
| `backend/plugins/` | the shipped plugins, each a signed package on the plugin API |
| `frontend/` | React 19, Vite, TanStack Query |
| `contract/`, `domain/` | the API contract in zod, shared by the client and its mock |
| `deploy/` | a Helm chart, Docker Compose and bare-metal files |

## Licence

Code: GPL-3.0-or-later, see [LICENSE](LICENSE) and [NOTICE](NOTICE).

VERA — digitization planning for libraries\
Copyright (C) 2026 Moravská zemská knihovna v Brně

## Acknowledgement

The software VERA was funded by the Institutional support for long term conceptual development of
a research organization (The Moravian Library) by the Czech Ministry of Culture.

Software VERA vznikl na základě institucionální podpory dlouhodobého koncepčního rozvoje výzkumné
organizace poskytované Ministerstvem kultury.
