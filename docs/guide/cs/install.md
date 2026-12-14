# Instalace

VERA lze nasadit přes [Helm na Kubernetes](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#3-with-helm). Chart je dostupný z repozitáře VERA; do lokální konfigurace repozitáře ho přidáte příkazem `helm repo add vera https://moravianlibrary.github.io/vera/charts`. Cluster potřebuje operátor CloudNativePG.

Na jednom serveru lze VERA spustit pomocí [Docker Compose](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#4-with-docker-compose), který spustí PostgreSQL, migraci, API, worker a webový server.

Možností je také [přímá instalace na server](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#5-bare-metal) z release tarballu.

## Rychlý start s Docker Compose

Připravte soubor prostředí podle úplného [postupu Docker Compose](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#4-with-docker-compose):

```sh
cd deploy/compose
cp .env.example .env
```

Vyplňte `.env` podle tabulky v instalační příručce a spusťte:

```sh
docker compose up -d --wait
```

Nastavte reverzní proxy s TLS před webovým serverem. Úplný postup, včetně nastavení prostředí a ověření instalace, je v [INSTALLATION.md, Docker Compose](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#4-with-docker-compose).
