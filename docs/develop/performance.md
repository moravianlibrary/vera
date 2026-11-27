# Performance and load tests

`make load` runs the pinned `grafana/k6:0.56.0` image against the local Compose stack. It generates
the production volume seed at 1×, 10×, 50× and 100×, resets the stack to each seed through the
testing backend's `/_engine/reset`, runs the selected scenarios, then writes SVG plots. The Compose
stack continues to use the production API, worker, frontend and observability images for measured
traffic. The temporary testing backend is used only to load seed data.

Create the Compose environment once with `make compose-up`, then supply the local account password
and run:

```sh
LOAD_PASSWORD='your-local-password' make load
```

The defaults are `SCALES="1 10 50 100"` and all seven scenarios. Select a subset or run a short
check with:

```sh
LOAD_PASSWORD='your-local-password' make load SCALES=1 SCENARIOS=browse SMOKE=1
```

`API_URL`, `LOAD_USERNAME`, `LOAD_PASSWORD`, `DURATION`, `VUS`, `RACE_VUS` and `PLAN_PAGES` can
configure the target and traffic. The local account must be able to read the tested views and
perform the enabled write scenarios. The generated seed's counts are recorded in each run's
`counts.json`. Results are written under `tools/load/out/<UTC-date>-<scale>x/`; each scenario has a
k6 summary JSON and raw time-series CSV. `bun tools/load/plot.ts tools/load/out/<run>...` creates
white-background SVG charts in `tools/load/out/charts/`. Copy the chosen charts to
`docs/develop/performance/` when recording a reviewed run.

## Scenarios

- **browse**: staff list Documents, Requests and Validations, then open a document detail, with
  think time between requests.
- **propose-burst**: 20 virtual users submit 50 proposals each in a single burst.
- **decide-race**: curators concurrently read and approve a pending proposal; k6 records attempted
  and successful decisions and fails on server errors.
- **plan**: generate a large list draft from available ready work and save the selected members.
- **background**: browse while reading task state to exercise the foreground paths used during
  background activity.
- **spike**: ramp from zero to 200 virtual users in one minute, hold, then ramp down.
- **soak**: steady browsing for 60 minutes by default; `SMOKE=1` shortens it to five minutes.

## Budgets

At 50 concurrent staff, list-page p95 must stay below 500 ms and detail p95 below 300 ms. Errors
must remain below 0.1%. k6 thresholds fail the run when these limits are exceeded. The soak should
also be observed with the API actuator metrics and PostgreSQL `pg_stat_activity`; memory and open
database connections should settle rather than grow steadily.

## Results

Reviewer: replace this placeholder after the full four-scale run. Include the UTC date, VERA
version, machine and the selected charts from `docs/develop/performance/`.

Date: _not run_

Version: _not recorded_

Machine: _not recorded_

Charts: _pending reviewer run_
