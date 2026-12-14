MAKEFLAGS += --no-print-directory

# ─── Frontend dev server ───
FRONTEND_PID := .frontend.pid
FRONTEND_LOG := .frontend.log

# ─── The Java testing backend, which the frontend's live mode proxies /api to ───
BACKEND_PORT ?= 8081
BACKEND_DB_PORT ?= 5433
JOURNEYS_BACKEND_PORT ?= 8091
JOURNEYS_PORT ?= 5290
JOURNEYS_DB ?= vera_journeys
SEED ?= base
SEED_NUMBER ?= 1
SCALE ?= 1
IMAGE_TAG ?= $(shell cat VERSION)
# VERA_TEST_WORKERS  frontend test workers (default 4)
# live: the dev servers talk to the backend, started for them; mock: to the in-browser mock.
API_MODE ?= live
api-env = VITE_API_MODE=$(API_MODE) VITE_API_PROXY_TARGET=http://127.0.0.1:$(BACKEND_PORT)
backend-for-api = $(if $(filter live,$(API_MODE)),backend-bg)

# ─── One frontend per fake user ───
# Each fake user gets its own port, by its place in this list: admin on 5201, curator on 5202…
MOCK_USERS := admin curator digitization staff reader no-access project-user
ROLES ?= $(MOCK_USERS)
ROLES_DIR := .dev-roles
ROLES_BASE_PORT := 5200
OPEN := $(shell command -v xdg-open 2>/dev/null || echo open)

.DEFAULT_GOAL := help
.PHONY: help up backend backend-bg backend-stop backend-build backend-test backend-db backend-db-stop backend-replay plugins replay record frontend-env frontend-install frontend-users frontend-user frontend-fault dev-frontend dev-frontend-bg dev-frontend-stop dev-roles dev-roles-stop dev-roles-status dev-roles-open build-frontend format format-check lint ui-check typecheck check test version-check set-version open-client docs docs-check openapi openapi-check seed-schema seed-schema-check plugin-schema plugin-schema-check obs-cluster obs-up obs-status obs-down obs-cluster-delete seed-volume journeys-up journeys-down journeys images images-import deploy-local deploy-local-down compose-up compose-down compose-delete fuzz mutation load compose-env release-signed release-assets images-push maven-pages chart-pages plugin-api-publish-check guide guide-serve guide-pages

help: ## Show available tasks
	@awk 'BEGIN {FS = ":.*##"} /^[a-zA-Z0-9_-]+:.*##/ {printf "  %-22s %s\n", $$1, $$2}' $(MAKEFILE_LIST)

up: dev-frontend ## Start the frontend

frontend-env: ## Create frontend/.env.local from the example when missing
	@test -f frontend/.env.local || cp frontend/.env.example frontend/.env.local
	@echo "Frontend environment ready at frontend/.env.local"

frontend-install: ## Install the dependencies of the frontend and the shared packages with Bun
	bun install

frontend-users: ## List available emulated users for the frontend
	@printf '%s\n' 'Available fake users: admin, curator, digitization, staff, reader, no-access, project-user'

frontend-user: ## Set the frontend fake user (make frontend-user MOCK_USER=reader)
	@test -n "$(MOCK_USER)" || { echo "Usage: make frontend-user MOCK_USER=reader"; exit 1; }
	@case "$(MOCK_USER)" in admin|curator|digitization|staff|reader|no-access|project-user) ;; *) echo "Unknown fake user: $(MOCK_USER). Run 'make frontend-users'."; exit 1 ;; esac
	cd frontend && bun -e 'const user = Bun.argv[1]; const file = Bun.file(".env.local"); let text = await file.exists() ? await file.text() : await Bun.file(".env.example").text(); if (/^VITE_MOCK_USER=/m.test(text)) text = text.replace(/^VITE_MOCK_USER=.*$$/m, "VITE_MOCK_USER=" + user); else text = text.trimEnd() + "\nVITE_MOCK_USER=" + user + "\n"; await Bun.write(".env.local", text); console.log("Frontend fake user set to " + user + ". Restart the dev server to apply it.");' "$(MOCK_USER)"

frontend-fault: ## Make the mock fail on purpose (make frontend-fault MOCK_FAULT=data; none ends it)
	@case "$(MOCK_FAULT)" in none|unavailable|data|slow) ;; *) echo "Usage: make frontend-fault MOCK_FAULT=none|unavailable|data|slow"; exit 1 ;; esac
	cd frontend && bun -e 'const fault = Bun.argv[1]; const file = Bun.file(".env.local"); let text = await file.exists() ? await file.text() : await Bun.file(".env.example").text(); if (/^VITE_MOCK_FAULT=/m.test(text)) text = text.replace(/^VITE_MOCK_FAULT=.*$$/m, "VITE_MOCK_FAULT=" + fault); else text = text.trimEnd() + "\nVITE_MOCK_FAULT=" + fault + "\n"; await Bun.write(".env.local", text); console.log("Mock fault set to " + fault + ". Restart the dev server to apply it.");' "$(MOCK_FAULT)"

backend-db: ## Start the local PostgreSQL 18 backend database (BACKEND_DB_PORT=5433)
	@if docker container inspect vera-backend-db >/dev/null 2>&1; then docker start vera-backend-db; else \
		docker run -d --name vera-backend-db -e POSTGRES_DB=vera -e POSTGRES_USER=vera -e POSTGRES_PASSWORD=vera \
		-p $(BACKEND_DB_PORT):5432 -v vera-backend-db:/var/lib/postgresql postgres:18; fi

backend-db-stop: ## Stop the local backend database container
	docker stop vera-backend-db

backend: backend-db ## Run the backend in the foreground (BACKEND_PORT=8081)
	cd backend && VERA_PORT=$(BACKEND_PORT) VERA_SEEDS_DIR=$(CURDIR)/seeds VERA_CONTRACT_DIR=$(CURDIR)/contract ./gradlew :testing:bootRun

backend-pid = $$(head -n 1 .backend.pid)
backend-is-running = test -f .backend.pid && \
	test "$$(ps -o lstart= -p $(backend-pid) 2>/dev/null)" = "$$(tail -n 1 .backend.pid)"

backend-bg: ## Run the backend in the background (pid in .backend.pid, logs in .backend.log)
	@if $(backend-is-running); then echo "Backend already running (pid $(backend-pid)) on http://127.0.0.1:$(BACKEND_PORT)"; exit 0; fi; \
	rm -f .backend.pid; \
	( cd backend && VERA_PORT=$(BACKEND_PORT) VERA_SEEDS_DIR=$(CURDIR)/seeds VERA_CONTRACT_DIR=$(CURDIR)/contract setsid sh -c \
		'{ echo $$$$; ps -o lstart= -p $$$$; } > ../.backend.pid.tmp && mv ../.backend.pid.tmp ../.backend.pid && exec ./gradlew :testing:bootRun' \
	) > .backend.log 2>&1 < /dev/null & \
	while ! test -f .backend.pid; do sleep 0.1; done; \
	tries=0; while ! grep -q "Started VeraTestingApplication" .backend.log && $(backend-is-running) && [ $$tries -lt 300 ]; do \
		sleep 0.1; tries=$$((tries + 1)); done; \
	if grep -q "Started VeraTestingApplication" .backend.log; then echo "Backend on http://127.0.0.1:$(BACKEND_PORT) (pid $(backend-pid))"; \
	else echo "Backend did not start, see .backend.log"; exit 1; fi

backend-stop: ## Stop the background backend
	@if ! test -f .backend.pid; then echo "Backend is not running (no .backend.pid)"; exit 0; fi; \
	if $(backend-is-running); then kill -- -"$(backend-pid)" && echo "Backend stopped (pid $(backend-pid))"; \
	else echo "Backend was not running: pid $(backend-pid) is gone or now belongs to another process"; fi; \
	rm -f .backend.pid

fuzz: ## Fuzz the testing backend API with Schemathesis
	./tools/fuzz/run.sh

mutation: ## Run PIT and Stryker mutation tests and write a dated summary
	cd backend && ./gradlew pitest
	bunx stryker run domain/stryker.config.json
	bunx stryker run contract/stryker.config.json
	bun tools/mutation/summary.ts

backend-reset: ## Reset the running backend to a seed (SEED=base)
	@curl -fsS -X POST -H 'Content-Type: application/json' -d '{"seed":"$(SEED)"}' http://127.0.0.1:$(BACKEND_PORT)/_engine/reset; echo

plugins: ## Build and sign the shipped plugin packages
	cd backend && ./gradlew :plugins:packages

images: ## Build the backend and frontend container images
	cd backend && ./gradlew -q :app:bootJar :plugins:packages :app:otelDist
	rm -rf backend/build/image && mkdir -p backend/build/image
	cp backend/app/build/libs/app-$$(cat VERSION).jar backend/build/image/vera.jar
	cp -r backend/plugins/build/packages backend/build/image/plugins
	cp seeds/installation.json seeds/installation-mzk.json backend/build/image/
	cp -r backend/app/build/otel backend/build/image/otel
	install -m 0555 backend/docker/entrypoint.sh backend/build/image/entrypoint.sh
	tar -C . --exclude=node_modules -cf - contract | tar -C backend/build/image -xf -
	docker build -f backend/Dockerfile -t vera-backend:$(IMAGE_TAG) backend/build/image
	docker build -f frontend/Dockerfile -t vera-frontend:$(IMAGE_TAG) .

images-import: ## Import the backend and frontend images into the k3d cluster
	@# direct mode: the default tools-node mode can fail and still report success. Direct mode now
	@# and then loses its stream ("closed pipe"), so it gets three tries.
	@for try in 1 2 3; do \
		k3d image import --mode direct vera-backend:$(IMAGE_TAG) vera-frontend:$(IMAGE_TAG) -c $(K3D_CLUSTER) && exit 0; \
		echo "Image import failed (try $$try of 3)"; sleep 5; done; exit 1

backend-build: ## Build the backend
	cd backend && ./gradlew build

backend-test: ## Run the backend tests
	cd backend && ./gradlew test

replay: ## Replay recordings against VERA_API_URL or the background backend
	@if [ -n "$(VERA_API_URL)" ]; then \
		cd replay && VERA_API_URL="$(VERA_API_URL)" bun test; \
	else \
		$(MAKE) backend-db || exit $$?; \
		(cd backend && ./gradlew :testing:pluginPackages) || exit $$?; \
		started=0; \
		if ! $(backend-is-running); then $(MAKE) backend-bg || exit $$?; started=1; fi; \
		trap 'if [ "$$started" = 1 ]; then $(MAKE) -C $(CURDIR) backend-stop; fi' EXIT; \
		cd $(CURDIR)/replay && VERA_REPLAY_PACKAGES=$(CURDIR)/backend/testing/build/plugin-packages VERA_API_URL=http://127.0.0.1:$(BACKEND_PORT) bun test; \
	fi

backend-replay: replay ## Alias for replay

record: ## Record mock API call lists through the frontend's MSW handlers
	cd frontend && TZ=Europe/Prague VITE_API_BASE_URL=http://recording.test/api bun recordings/record.ts

dev-frontend: frontend-env $(backend-for-api) ## Run the frontend dev server (API_MODE=live against the backend, or mock)
	cd frontend && $(api-env) bun run dev

# The server runs in its own session and records its own pid, which is also its process group,
# so stopping it signals bun and the vite child it spawns together. The pid file also holds the
# process start time: a pid the system has since reused for something else has a different one,
# so a stale file is never trusted.
frontend-pid = $$(head -n 1 $(FRONTEND_PID))
frontend-is-running = test -f $(FRONTEND_PID) && \
	test "$$(ps -o lstart= -p $(frontend-pid) 2>/dev/null)" = "$$(tail -n 1 $(FRONTEND_PID))"

dev-frontend-bg: frontend-env $(backend-for-api) ## Run the frontend dev server in the background (API_MODE=live against the backend, or mock; pid in .frontend.pid)
	@if $(frontend-is-running); then \
		echo "Frontend already running (pid $(frontend-pid))"; exit 0; \
	fi; \
	rm -f $(FRONTEND_PID); \
	( cd frontend && $(api-env) setsid sh -c '{ echo $$$$; ps -o lstart= -p $$$$; } > ../$(FRONTEND_PID).tmp && \
		mv ../$(FRONTEND_PID).tmp ../$(FRONTEND_PID) && exec bun run dev' \
	) > $(FRONTEND_LOG) 2>&1 < /dev/null & \
	while ! test -f $(FRONTEND_PID); do sleep 0.1; done; \
	echo "Frontend started (pid $(frontend-pid)), logs in $(FRONTEND_LOG)"

dev-frontend-stop: ## Stop the background frontend dev server
	@if ! test -f $(FRONTEND_PID); then echo "Frontend is not running (no $(FRONTEND_PID))"; exit 0; fi; \
	if $(frontend-is-running); then \
		kill -- -"$(frontend-pid)" && echo "Frontend stopped (pid $(frontend-pid))"; \
	else \
		echo "Frontend was not running: pid $(frontend-pid) is gone or now belongs to another process"; \
	fi; \
	rm -f $(FRONTEND_PID)

journeys-backend-pid = $$(head -n 1 .journeys-backend.pid)
journeys-backend-is-running = test -f .journeys-backend.pid && \
	test "$$(ps -o lstart= -p $(journeys-backend-pid) 2>/dev/null)" = "$$(tail -n 1 .journeys-backend.pid)"
journeys-frontend-pid = $$(head -n 1 .journeys-frontend.pid)
journeys-frontend-is-running = test -f .journeys-frontend.pid && \
	test "$$(ps -o lstart= -p $(journeys-frontend-pid) 2>/dev/null)" = "$$(tail -n 1 .journeys-frontend.pid)"

journeys-up: ## Start the isolated journeys backend and frontend
	$(MAKE) backend-db
	@if ! docker exec vera-backend-db psql -U vera -d vera -tAc "SELECT 1 FROM pg_database WHERE datname='$(JOURNEYS_DB)'" | grep -q 1; then docker exec vera-backend-db createdb -U vera $(JOURNEYS_DB); fi
	cd backend && ./gradlew -q :testing:bootJar :testing:pluginPackages && ./gradlew -q :testing:javaLauncher > ../.journeys-backend.java
	@if $(journeys-backend-is-running); then echo "Journeys backend already running (pid $(journeys-backend-pid))"; else \
		rm -f .journeys-backend.pid; \
		( cd backend && VERA_PORT=$(JOURNEYS_BACKEND_PORT) VERA_SEEDS_DIR=$(CURDIR)/seeds VERA_CONTRACT_DIR=$(CURDIR)/contract VERA_DB_URL=jdbc:postgresql://localhost:$(BACKEND_DB_PORT)/$(JOURNEYS_DB) setsid sh -c \
			'{ echo $$$$; ps -o lstart= -p $$$$; } > ../.journeys-backend.pid.tmp && mv ../.journeys-backend.pid.tmp ../.journeys-backend.pid && exec "$$(cat ../.journeys-backend.java)" -jar testing/build/libs/testing-$$(cat ../VERSION).jar' \
		) > .journeys-backend.log 2>&1 < /dev/null & \
		while ! test -f .journeys-backend.pid; do sleep 0.1; done; \
		tries=0; while ! grep -q "Started VeraTestingApplication" .journeys-backend.log && $(journeys-backend-is-running) && [ $$tries -lt 1200 ]; do sleep 0.1; tries=$$((tries + 1)); done; \
		if grep -q "Started VeraTestingApplication" .journeys-backend.log; then echo "Journeys backend started"; else echo "Journeys backend did not start, see .journeys-backend.log"; exit 1; fi; fi
	@if $(journeys-frontend-is-running); then echo "Journeys frontend already running (pid $(journeys-frontend-pid))"; else \
		rm -f .journeys-frontend.pid; \
		( cd frontend && VITE_API_MODE=live VITE_API_PROXY_TARGET=http://127.0.0.1:$(JOURNEYS_BACKEND_PORT) setsid sh -c \
			'{ echo $$$$; ps -o lstart= -p $$$$; } > ../.journeys-frontend.pid.tmp && mv ../.journeys-frontend.pid.tmp ../.journeys-frontend.pid && exec bun run dev --host 127.0.0.1 --port $(JOURNEYS_PORT) --strictPort' \
		) > .journeys-frontend.log 2>&1 < /dev/null & \
		while ! test -f .journeys-frontend.pid; do sleep 0.1; done; \
		tries=0; while ! grep -q "Local:" .journeys-frontend.log && $(journeys-frontend-is-running) && [ $$tries -lt 100 ]; do sleep 0.1; tries=$$((tries + 1)); done; \
		if grep -q "Local:" .journeys-frontend.log; then echo "Journeys frontend started"; else echo "Journeys frontend did not start, see .journeys-frontend.log"; exit 1; fi; fi

journeys-down: ## Stop the isolated journeys backend and frontend
	@if test -f .journeys-backend.pid; then if $(journeys-backend-is-running); then kill -- -"$(journeys-backend-pid)" && echo "Journeys backend stopped"; fi; rm -f .journeys-backend.pid; fi
	@if test -f .journeys-frontend.pid; then if $(journeys-frontend-is-running); then kill -- -"$(journeys-frontend-pid)" && echo "Journeys frontend stopped"; fi; rm -f .journeys-frontend.pid; fi

# A stack that answers is up, whatever ps can see (a sandbox may not see processes started outside it).
journeys-answer = curl -fsS -o /dev/null http://127.0.0.1:$(JOURNEYS_BACKEND_PORT)/api/login && \
	curl -fsS -o /dev/null http://127.0.0.1:$(JOURNEYS_PORT)/

journeys: ## Run Playwright user journeys against the isolated stack
	@started=0; if ! { $(journeys-answer); }; then $(MAKE) journeys-up || exit $$?; started=1; fi; \
	trap 'if [ "$$started" = 1 ]; then $(MAKE) -C $(CURDIR) journeys-down; fi' EXIT; \
	cd journeys && VERA_JOURNEYS_URL=http://127.0.0.1:$(JOURNEYS_PORT) VERA_JOURNEYS_BACKEND=http://127.0.0.1:$(JOURNEYS_BACKEND_PORT) bunx playwright test $(SPEC)

# Shell helpers for the per-user servers, the same pid-and-start-time scheme as above:
# `port_of <user>` prints the user's port; `host_of <user>` prints the loopback address the user's
# server listens on. Each has its own, so each browser window keeps its own session cookie (cookies
# are per host, not per port). `is_running <pidfile>` checks the pid file is live.
roles-shell = \
	port_of() { i=1; for user in $(MOCK_USERS); do \
		if [ "$$user" = "$$1" ]; then echo $$(($(ROLES_BASE_PORT) + i)); return; fi; \
		i=$$((i + 1)); done; }; \
	host_of() { i=1; for user in $(MOCK_USERS); do \
		if [ "$$user" = "$$1" ]; then echo "127.0.0.$$i"; return; fi; \
		i=$$((i + 1)); done; }; \
	is_running() { test -f "$$1" && \
		test "$$(ps -o lstart= -p "$$(head -n 1 "$$1")" 2>/dev/null)" = "$$(tail -n 1 "$$1")"; }

dev-roles: frontend-env $(backend-for-api) ## Run a background dev server per fake user against the backend (ROLES="admin reader" for some)
	@$(roles-shell); mkdir -p $(ROLES_DIR); \
	for role in $(ROLES); do \
		port=$$(port_of "$$role"); \
		host=$$(host_of "$$role"); \
		if [ -z "$$port" ]; then echo "Unknown fake user: $$role. Run 'make frontend-users'."; exit 1; fi; \
		pidfile=$(ROLES_DIR)/$$role.pid; log=$(ROLES_DIR)/$$role.log; \
		if is_running "$$pidfile"; then echo "$$role already running on http://$$host:$$port/"; continue; fi; \
		rm -f "$$pidfile"; \
		( cd frontend && VITE_MOCK_USER="$$role" $(api-env) setsid sh -c \
			'{ echo $$$$; ps -o lstart= -p $$$$; } > "$$0.tmp" && mv "$$0.tmp" "$$0" && exec bun run dev --host "$$2" --port "$$1" --strictPort' \
			"../$$pidfile" "$$port" "$$host" > "../$$log" 2>&1 < /dev/null & ); \
		while ! test -f "$$pidfile"; do sleep 0.1; done; \
		tries=0; while ! grep -q "Local:" "$$log" && is_running "$$pidfile" && [ $$tries -lt 100 ]; do \
			sleep 0.1; tries=$$((tries + 1)); done; \
		if grep -q "Local:" "$$log"; then echo "$$role on http://$$host:$$port/"; \
		else echo "$$role did not start, see $$log"; fi; \
	done

dev-roles-stop: ## Stop the per-user dev servers (ROLES="admin reader" for some)
	@$(roles-shell); \
	for role in $(ROLES); do \
		pidfile=$(ROLES_DIR)/$$role.pid; \
		test -f "$$pidfile" || continue; \
		if is_running "$$pidfile"; then kill -- -"$$(head -n 1 "$$pidfile")" && echo "$$role stopped"; \
		else echo "$$role was not running"; fi; \
		rm -f "$$pidfile"; \
	done

dev-roles-status: ## Show which per-user dev servers run, and where
	@$(roles-shell); \
	for role in $(MOCK_USERS); do \
		if is_running "$(ROLES_DIR)/$$role.pid"; then echo "  $$role	http://$$(host_of "$$role"):$$(port_of "$$role")/"; \
		else echo "  $$role	stopped"; fi; \
	done

dev-roles-open: ## Open every running per-user dev server in the browser
	@$(roles-shell); opened=0; \
	for role in $(ROLES); do \
		if is_running "$(ROLES_DIR)/$$role.pid"; then \
			$(OPEN) "http://$$(host_of "$$role"):$$(port_of "$$role")/" > /dev/null 2>&1 & opened=1; fi; \
	done; \
	if [ $$opened -eq 0 ]; then echo "No per-user dev server is running. Start them with 'make dev-roles'."; fi

build-frontend: ## Build the frontend for production
	cd frontend && bun run build

format: ## Format frontend source files
	cd frontend && bun run format

format-check: ## Check frontend formatting
	cd frontend && bun run format:check

lint: ## Lint frontend source files
	cd frontend && bun run lint

ui-check: ## Check the frontend against the UI gates (frontend/ui-gates.md)
	cd frontend && bun run check:ui

typecheck: ## Type-check the frontend and the shared packages
	cd frontend && bun run typecheck
	cd contract && bun run typecheck
	cd domain && bun run typecheck
	cd seeds/tools && bun run typecheck
	cd replay && bun run typecheck
	cd journeys && bun run typecheck

# check and test do not build the backend; they will once the backend builds in CI.
check: format-check lint ui-check typecheck version-check docs-check openapi-check seed-schema-check plugin-schema-check event-catalogue-check helm-check ## Run the project checks

docs: ## Rewrite the generated blocks in the reference from the code
	cd frontend && bun ../docs/tools/docs.ts

docs-check: ## Check the reference: generated blocks, rule IDs, links
	cd frontend && bun ../docs/tools/docs.ts --check

helm-check: ## Lint and render the Helm chart observability variants
	tools/helm/check.sh

openapi: ## Write contract/openapi.json from the endpoint table
	cd contract && bun tools/openapi.ts

openapi-check: ## Check contract/openapi.json against the endpoint table
	cd contract && bun tools/openapi.ts --check

seed-schema: ## Write JSON Schemas for the complete and patch seed formats
	cd contract && bun tools/seed-schema.ts

seed-schema-check: ## Check the committed seed JSON Schemas
	cd contract && bun tools/seed-schema.ts --check

plugin-schema: ## Write the plugin descriptor JSON Schema
	cd contract && bun tools/plugin-schema.ts

plugin-schema-check: ## Check the committed plugin descriptor JSON Schema
	cd contract && bun tools/plugin-schema.ts --check

test: ## Run the frontend tests and the shared packages' tests
	cd frontend && bun run test
	cd contract && bun test
	cd domain && bun test
	cd seeds/tools && bun test
	cd replay && bun test refusal-coverage.test.ts src/coverage.test.ts src/endpoints.test.ts src/instants.test.ts src/recording.test.ts src/selection.test.ts

version-check: ## Ensure the frontend package and the Helm chart match VERSION
	@test "$$(node -p "require('./frontend/package.json').version")" = "$$(cat VERSION)" || { echo "frontend/package.json and VERSION differ"; exit 1; }
	@test "$$(sed -n 's/^appVersion: "\(.*\)"$$/\1/p' deploy/helm/vera/Chart.yaml)" = "$$(cat VERSION)" || { echo "the chart's appVersion and VERSION differ"; exit 1; }
	@test "$$(sed -n 's/^version: //p' deploy/helm/vera/Chart.yaml)" = "$$(cat VERSION)" || { echo "the chart's version and VERSION differ"; exit 1; }

set-version: ## Set VERSION, the frontend package, the Helm chart and the OpenAPI document (VERSION=x.y.z); Gradle reads VERSION
	@test -n "$(VERSION)" || { echo "Usage: make set-version VERSION=x.y.z"; exit 1; }
	@printf '%s\n' "$(VERSION)" > VERSION
	cd frontend && bun -e 'const p = await Bun.file("package.json").json(); p.version = "$(VERSION)"; await Bun.write("package.json", JSON.stringify(p, null, 2) + "\n")'
	sed -i 's/^version: .*/version: $(VERSION)/; s/^appVersion: .*/appVersion: "$(VERSION)"/' deploy/helm/vera/Chart.yaml
	$(MAKE) openapi

seed-volume: ## Generate the production-sized seed (SEED_NUMBER=1 SCALE=1)
	bun seeds/tools/seed-volume.ts --seed $(SEED_NUMBER) --scale $(SCALE)

open-client: dev-frontend ## Start the client

# The observability stack (DEC-0017) in a local k3d cluster of its own: HyperDX on
# http://localhost:8300, OpenTelemetry on localhost:4317 (gRPC) and :4318 (HTTP).
K3D_CLUSTER ?= vera
OBS_CONTEXT = k3d-$(K3D_CLUSTER)

obs-cluster: ## Create the local k3d cluster (VERA, Keycloak, Mailpit, observability ports), if it is missing
	@k3d cluster list $(K3D_CLUSTER) >/dev/null 2>&1 || k3d cluster create $(K3D_CLUSTER) \
		-p "8300:8300@loadbalancer" -p "4317:4317@loadbalancer" -p "4318:4318@loadbalancer" \
		-p "8400:8400@loadbalancer" -p "8480:8480@loadbalancer" -p "8025:8025@loadbalancer" \
		--volume "$(CURDIR)/deploy/k3d/resolv.conf:/etc/k3d-resolv.conf@server:0" \
		--k3s-arg "--resolv-conf=/etc/k3d-resolv.conf@server:0" --wait
	@k3d cluster start $(K3D_CLUSTER) >/dev/null 2>&1 || true

obs-up: obs-cluster ## Install or upgrade the local observability stack (HyperDX on http://localhost:8300)
	helm upgrade --install vera deploy/helm/vera -f deploy/helm/vera/values-local.yaml \
		--namespace vera --create-namespace --kube-context $(OBS_CONTEXT) --wait --timeout 15m

# ─── The local deployment: VERA as production runs it, in the k3d cluster ───
# OBS=1 adds the observability stack (ClickHouse alone wants about 2 GB). The first administrator's
# password is made once and kept in .deploy-local.env.
OBS ?= 0
DEPLOY_ENV := .deploy-local.env

deploy-local: obs-cluster images images-import ## Install VERA into the local k3d cluster (VERA on http://localhost:8400)
	@test -f $(DEPLOY_ENV) || { \
		echo "ADMIN_EMAIL=admin@vera.localhost"; \
		echo "ADMIN_PASSWORD=$$(head -c 18 /dev/urandom | base64 | tr -d '/+=')"; \
		echo "CLICKHOUSE_PASSWORD=$$(head -c 24 /dev/urandom | base64 | tr -d '/+=')"; \
		} > $(DEPLOY_ENV)
	@grep -q '^CLICKHOUSE_PASSWORD=' $(DEPLOY_ENV) || echo "CLICKHOUSE_PASSWORD=$$(head -c 24 /dev/urandom | base64 | tr -d '/+=')" >> $(DEPLOY_ENV)
	helm upgrade --install cnpg cloudnative-pg --repo https://cloudnative-pg.github.io/charts \
		--namespace cnpg-system --create-namespace --kube-context $(OBS_CONTEXT) --wait
	@. ./$(DEPLOY_ENV); helm upgrade --install vera deploy/helm/vera -f deploy/helm/vera/values-local.yaml \
		--namespace vera --create-namespace --kube-context $(OBS_CONTEXT) \
		--set observability.enabled=$(if $(filter 1,$(OBS)),true,false) \
		--set vera.allowTestPluginKey=true \
		--set vera.secret.firstAdminEmail="$$ADMIN_EMAIL" --set vera.secret.firstAdminPassword="$$ADMIN_PASSWORD" \
		$(if $(filter 1,$(OBS)),--set vera.secret.clickhousePassword="$$CLICKHOUSE_PASSWORD") \
		$${OTEL_KEY:+--set observability.ingestionKey="$$OTEL_KEY"} --wait --timeout 15m
	@# CoreDNS reads the keycloak.localhost rewrite (coredns-custom) when it restarts.
	kubectl --context $(OBS_CONTEXT) -n kube-system rollout restart deployment coredns
	@. ./$(DEPLOY_ENV); echo "VERA on http://localhost:8400 — first administrator $$ADMIN_EMAIL / $$ADMIN_PASSWORD"; \
		echo "Keycloak on http://keycloak.localhost:8480 (staff/staff-password, curator/curator-password, digitizer/digitization-password); Mailpit on http://localhost:8025"

deploy-local-down: ## Uninstall VERA from the local k3d cluster; the cluster and its volumes stay
	helm uninstall vera --namespace vera --kube-context $(OBS_CONTEXT)

obs-status: ## Show the local observability stack's pods and services
	kubectl --context $(OBS_CONTEXT) -n vera get pods,svc

obs-down: ## Uninstall the local observability stack; the cluster and its volumes stay
	helm uninstall vera --namespace vera --kube-context $(OBS_CONTEXT)

obs-cluster-delete: ## Delete the local k3d cluster, with everything it recorded
	k3d cluster delete $(K3D_CLUSTER)

# VERA with Docker Compose (deploy/compose), with the MZK seed, Keycloak and Mailpit, on
# http://localhost:8500. OBS=1 adds the observability stack (HyperDX on http://localhost:8350).
# The secrets are made once and kept in deploy/compose/.env.
COMPOSE_DIR := deploy/compose
COMPOSE = VERA_TAG=$(IMAGE_TAG) VERA_INSTALLATION_SEED=/app/installation-mzk.json \
	COMPOSE_PROFILES=local$(if $(filter 1,$(OBS)),$(comma)observability) \
	$(if $(filter 1,$(OBS)),VERA_OTEL_ENDPOINT=http://otel-collector:4318 VERA_OTEL_UPSTREAM=http://otel-collector:4318 VERA_OTEL_ACCESS=web-otel:4317) \
	docker compose --project-directory $(COMPOSE_DIR)
comma := ,

compose-env: ## Create the local Compose environment file if it is missing
	@test -f $(COMPOSE_DIR)/.env || { \
		sed -e "s|^VERA_FIRST_ADMIN_EMAIL=.*|VERA_FIRST_ADMIN_EMAIL=admin@vera.localhost|" \
			-e "s|^VERA_FIRST_ADMIN_PASSWORD=.*|VERA_FIRST_ADMIN_PASSWORD=$$(head -c 18 /dev/urandom | base64 | tr -d '/+=')|" \
			-e "s|^VERA_DB_PASSWORD=.*|VERA_DB_PASSWORD=$$(head -c 18 /dev/urandom | base64 | tr -d '/+=')|" \
			-e "s|^CLICKHOUSE_PASSWORD=.*|CLICKHOUSE_PASSWORD=$$(head -c 18 /dev/urandom | base64 | tr -d '/+=')|" \
			$(COMPOSE_DIR)/.env.example > $(COMPOSE_DIR)/.env; \
		sed -i 's|^VERA_PLUGIN_ALLOW_TEST_KEY=.*|VERA_PLUGIN_ALLOW_TEST_KEY=true|' $(COMPOSE_DIR)/.env; }

compose-up: images compose-env ## Run VERA with Docker Compose (http://localhost:8500; OBS=1 adds HyperDX on 8350)
	$(COMPOSE) up -d --wait
	@. ./$(COMPOSE_DIR)/.env; echo "VERA on http://localhost:8500 — first administrator $$VERA_FIRST_ADMIN_EMAIL / $$VERA_FIRST_ADMIN_PASSWORD"; \
		echo "Keycloak on http://keycloak.localhost:8580 (staff/staff-password, curator/curator-password, digitizer/digitization-password); Mailpit on http://localhost:8525"; \
		$(if $(filter 1,$(OBS)),echo "HyperDX on http://localhost:8350";) true

compose-down: ## Stop VERA in Docker Compose; the volumes stay (compose-delete removes them)
	$(COMPOSE) down

compose-delete: ## Stop VERA in Docker Compose and delete its volumes, with everything it recorded
	$(COMPOSE) down --volumes

load: compose-env ## Run generated-data k6 performance scenarios (SCALES="1 10 50 100" SCENARIOS="browse propose-burst decide-race plan background spike soak" SMOKE=1)
	cd backend && ./gradlew :testing:bootJar
	bash tools/load/run.sh

event-catalogue: ## Write the shared event catalogue
	cd contract && bun tools/event-catalogue.ts

event-catalogue-check: ## Check the shared event catalogue
	cd contract && bun tools/event-catalogue.ts --check

.PHONY: chaos compose-env deploy-wizard dist

CHAOS_SCENARIO ?= $(SCENARIO)
CHAOS_OBS ?= 0
CHAOS_COMMA := ,
CHAOS_PROFILES = local,chaos$(if $(filter 1,$(CHAOS_OBS)),$(CHAOS_COMMA)observability,)
CHAOS_COMPOSE = VERA_TAG=$(IMAGE_TAG) VERA_INSTALLATION_SEED=/app/installation-mzk.json VERA_DB_HOST=toxiproxy \
	COMPOSE_PROFILES=$(CHAOS_PROFILES) VERA_OTEL_ENDPOINT=$(if $(filter 1,$(CHAOS_OBS)),http://otel-collector:4318,) \
	VERA_OTEL_UPSTREAM=$(if $(filter 1,$(CHAOS_OBS)),http://otel-collector:4318,) \
	docker compose -p vera-chaos --project-directory $(COMPOSE_DIR) \
		-f $(COMPOSE_DIR)/compose.yaml -f $(COMPOSE_DIR)/compose.chaos.yaml -f $(COMPOSE_DIR)/compose.chaos-publish.yaml

chaos: images compose-env ## Run chaos scenarios (CHAOS_SCENARIO="db-down db-slow", all when empty; CHAOS_OBS=1 enables collector tests)
	@set -e; cleanup() { $(CHAOS_COMPOSE) down --volumes; }; trap cleanup EXIT INT TERM; \
	$(CHAOS_COMPOSE) up -d toxiproxy chaos-catalog; \
	toxiproxy_port=$$($(CHAOS_COMPOSE) port toxiproxy 8474 | awk -F: '{print $$NF}'); \
	ready=0; for try in 1 2 3 4 5 6 7 8 9 10; do if curl -fsS "http://127.0.0.1:$$toxiproxy_port/version" >/dev/null; then ready=1; break; fi; sleep 1; done; \
	test "$$ready" -eq 1; \
	if ! $(CHAOS_COMPOSE) up -d --wait; then $(CHAOS_COMPOSE) logs migrate; exit 1; fi; \
	frontend_port=$$($(CHAOS_COMPOSE) port frontend 8080 | awk -F: '{print $$NF}'); \
	set -a; . ./$(COMPOSE_DIR)/.env; set +a; \
	if [ -n "$(CHAOS_SCENARIO)" ]; then VERA_CHAOS_API="http://127.0.0.1:$$frontend_port/api" TOXIPROXY_API="http://127.0.0.1:$$toxiproxy_port" CHAOS_OBS=$(CHAOS_OBS) bun tools/chaos/run.ts $(CHAOS_SCENARIO); \
	else VERA_CHAOS_API="http://127.0.0.1:$$frontend_port/api" TOXIPROXY_API="http://127.0.0.1:$$toxiproxy_port" CHAOS_OBS=$(CHAOS_OBS) bun tools/chaos/run.ts; fi

deploy-wizard: ## Build the self-contained deployment wizard
	bun tools/deploy-wizard/src/main.ts

dist: images deploy-wizard ## Build the release tarball
	rm -rf dist/vera-$(IMAGE_TAG)
	mkdir -p dist/vera-$(IMAGE_TAG)/plugins dist/vera-$(IMAGE_TAG)/contract dist/vera-$(IMAGE_TAG)/seeds dist/vera-$(IMAGE_TAG)/otel dist/vera-$(IMAGE_TAG)/client dist/vera-$(IMAGE_TAG)/deploy/bare-metal dist/vera-$(IMAGE_TAG)/bin
	cp backend/build/image/vera.jar dist/vera-$(IMAGE_TAG)/
	cp -r backend/build/image/plugins/. dist/vera-$(IMAGE_TAG)/plugins/
	cp -r backend/build/image/contract/. dist/vera-$(IMAGE_TAG)/contract/
	cp seeds/installation.json seeds/installation-mzk.json dist/vera-$(IMAGE_TAG)/seeds/
	cp -r backend/build/image/otel/. dist/vera-$(IMAGE_TAG)/otel/
	cp deploy/bare-metal/vera dist/vera-$(IMAGE_TAG)/bin/vera
	cp deploy/bare-metal/vera-*.service deploy/bare-metal/nginx.conf deploy/bare-metal/vera.env.example dist/vera-$(IMAGE_TAG)/deploy/bare-metal/
	cd frontend && VITE_OTEL_CONFIG=/telemetry.json bun run build
	cp -r frontend/dist/. dist/vera-$(IMAGE_TAG)/client/
	tar -C dist -czf dist/vera-$(IMAGE_TAG).tar.gz vera-$(IMAGE_TAG)
	rm -rf dist/vera-$(IMAGE_TAG)

PASS_KEYSTORE ?= mzk/vera/plugin-signing/keystore
PASS_PASSWORD ?= mzk/vera/plugin-signing/password
PLUGIN_KEY_ALIAS ?= vera-plugins

release-signed: ## Build dist with MZK's signing key and verify every plugin
	@set -eu; runtime=/run/user/$$(id -u); test -d "$$runtime" || runtime="$${TMPDIR:-/tmp}"; \
	keystore=$$(mktemp "$$runtime/vera-plugin-keystore.XXXXXX"); trap 'rm -f "$$keystore"' EXIT HUP INT TERM; chmod 600 "$$keystore"; \
	pass show "$(PASS_KEYSTORE)" | base64 -d > "$$keystore"; test -s "$$keystore" || { echo "No keystore from pass $(PASS_KEYSTORE)"; exit 1; }; \
	password=$$(pass show "$(PASS_PASSWORD)"); test -n "$$password" || { echo "No password from pass $(PASS_PASSWORD)"; exit 1; }; \
	export VERA_PLUGIN_KEYSTORE="$$keystore" VERA_PLUGIN_KEYSTORE_PASSWORD="$$password" VERA_PLUGIN_KEY_ALIAS="$(PLUGIN_KEY_ALIAS)"; \
	$(MAKE) dist; tools/release/verify-plugins.sh deploy/certificates/vera-plugins.pem backend/plugins/build/packages/*.jar

release-assets: plugin-api-publish-check ## Assemble verified release artifacts under dist/assets
	@test -f "dist/vera-$(IMAGE_TAG).tar.gz" || { echo "Missing dist/vera-$(IMAGE_TAG).tar.gz; run make release-signed first"; exit 1; }
	@tools/release/verify-plugins.sh deploy/certificates/vera-plugins.pem backend/plugins/build/packages/*.jar
	rm -rf dist/assets && mkdir -p dist/assets
	cp backend/plugins/build/packages/*.jar deploy/certificates/vera-plugins.pem dist/vera-$(IMAGE_TAG).tar.gz dist/assets/
	tools/helm/check.sh
	helm package deploy/helm/vera -d dist/assets
	cd dist/assets && sha256sum *.jar *.pem *.tar.gz *.tgz > SHA256SUMS

maven-pages: ## Publish the plugin API to a gh-pages checkout (PAGES=path)
	@test -n "$(PAGES)" || { echo "Usage: make maven-pages PAGES=/path/to/gh-pages"; exit 1; }
	@test -d "$(PAGES)" || { echo "No gh-pages checkout at $(PAGES)"; exit 1; }
	@test ! -e "$(PAGES)/maven/cz/mzk/vera/plugin-api/$(shell cat VERSION)" || { echo "plugin-api version $(shell cat VERSION) already exists in $(PAGES)/maven"; exit 1; }
	cd backend && ./gradlew :plugin-api:publish -PmavenPagesDir="$(abspath $(PAGES))/maven"

chart-pages: ## Add the chart to a gh-pages checkout (PAGES=path)
	@test -n "$(PAGES)" || { echo "Usage: make chart-pages PAGES=/path/to/gh-pages"; exit 1; }
	@test -d "$(PAGES)" || { echo "No gh-pages checkout at $(PAGES)"; exit 1; }
	@test -f "dist/assets/vera-$(IMAGE_TAG).tgz" || { echo "Missing dist/assets/vera-$(IMAGE_TAG).tgz; run make release-assets first"; exit 1; }
	@test ! -e "$(PAGES)/charts/vera-$(IMAGE_TAG).tgz" || { echo "chart version $(IMAGE_TAG) already exists in $(PAGES)/charts"; exit 1; }
	mkdir -p "$(PAGES)/charts"
	cp "dist/assets/vera-$(IMAGE_TAG).tgz" "$(PAGES)/charts/"
	cd "$(PAGES)" && helm repo index charts --url https://moravianlibrary.github.io/vera/charts

plugin-api-publish-check: ## Check that the plugin API Maven repository is usable
	@set -eu; repo=$$(mktemp -d); trap 'rm -rf "$$repo"' EXIT HUP INT TERM; \
	  (cd backend && ./gradlew :plugin-api:publish -PmavenPagesDir="$$repo"); \
	  artifact="$$repo/cz/mzk/vera/plugin-api/$$(cat VERSION)"; \
	  for file in plugin-api-$$(cat VERSION).jar plugin-api-$$(cat VERSION).pom plugin-api-$$(cat VERSION)-sources.jar plugin-api-$$(cat VERSION)-javadoc.jar; do \
	    test -s "$$artifact/$$file" && test -s "$$artifact/$$file.sha256" || { echo "Missing published file or checksum: $$file"; exit 1; }; \
	  done; \
	  metadata="$$repo/cz/mzk/vera/plugin-api/maven-metadata.xml"; \
	  test -s "$$metadata" && test -s "$$metadata.sha256" && grep -q "<version>$$(cat VERSION)</version>" "$$metadata" || { echo "Maven metadata does not list $$(cat VERSION)"; exit 1; }

images-push: ## Push tagged VERA images to REGISTRY
	@test -n "$(REGISTRY)" || { echo "Usage: make images-push REGISTRY=registry.example/vera"; exit 1; }
	docker tag vera-backend:$(IMAGE_TAG) $(REGISTRY)/vera-backend:$(IMAGE_TAG)
	docker tag vera-frontend:$(IMAGE_TAG) $(REGISTRY)/vera-frontend:$(IMAGE_TAG)
	docker push $(REGISTRY)/vera-backend:$(IMAGE_TAG)
	docker push $(REGISTRY)/vera-frontend:$(IMAGE_TAG)

guide: ## Build the user guide with MkDocs in an isolated virtual environment
	python3 -m venv build/guide-venv
	build/guide-venv/bin/pip install -r docs/guide/requirements.txt
	build/guide-venv/bin/mkdocs build --strict --site-dir build/guide

guide-serve: ## Preview the user guide with MkDocs
	python3 -m venv build/guide-venv
	build/guide-venv/bin/pip install -r docs/guide/requirements.txt
	build/guide-venv/bin/mkdocs serve

guide-pages: guide ## Publish the user guide to a gh-pages checkout (PAGES=path), keeping charts/ and maven/
	@test -n "$(PAGES)" || { echo "Usage: make guide-pages PAGES=/path/to/gh-pages"; exit 1; }
	@test -d "$(PAGES)" || { echo "No gh-pages checkout at $(PAGES)"; exit 1; }
	find "$(PAGES)" -mindepth 1 -maxdepth 1 ! -name .git ! -name charts ! -name maven ! -name .nojekyll -exec rm -rf {} +
	cp -r build/guide/. "$(PAGES)/"
	touch "$(PAGES)/.nojekyll"
