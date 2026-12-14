# Install

VERA can run on Kubernetes with [Helm](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#3-with-helm). The chart is available from VERA's repository; add it with `helm repo add vera https://moravianlibrary.github.io/vera/charts`. The cluster needs the CloudNativePG operator.

On one server, VERA can run with [Docker Compose](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#4-with-docker-compose), which starts PostgreSQL, the migration, API, worker and web server.

A third option is [bare metal](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#5-bare-metal), using the release tarball.

## Docker Compose quick start

Prepare the environment file using the full [Docker Compose instructions](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#4-with-docker-compose):

```sh
cd deploy/compose
cp .env.example .env
```

Fill in `.env` using the table in the installation manual, then start the services:

```sh
docker compose up -d --wait
```

Put a TLS-enabled reverse proxy in front of the web server. The full procedure, including environment settings and checking the installation, is in [INSTALLATION.md, Docker Compose](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#4-with-docker-compose).
