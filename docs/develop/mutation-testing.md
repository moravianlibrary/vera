# Mutation testing

Mutation testing checks whether tests notice small, deliberate changes to production code. A
surviving mutant is a change the tests allowed through; inspect it and add a focused test when the
behavior matters.

Run `make mutation` before a release. It runs PIT first, then Stryker on the TypeScript domain,
then Stryker on contract queries, and finally writes a dated report to
`tools/mutation/out/<date>/summary.md`. Mutation testing is intentionally separate from
`make test` and `make check`; it can take a long time.

PIT targets `backend/domain` and the shipped plugin modules for Aleph OAI, Kramerius,
PriorityThenMix, JqCustody, MaterialType, ShelfMarkToSize, SMTP mail, and mailto messages. Run
`cd backend && ./gradlew pitest` to run only those Java modules. Each module writes HTML and XML
reports under its Gradle build directory.

Stryker targets `domain/src/` and `contract/src/queries/`, using each module's Bun test suite.
Its JSON and HTML reports are under `domain/reports/mutation/` and
`contract/reports/mutation/`. Run one module directly with
`bunx stryker run domain/stryker.config.json` or
`bunx stryker run contract/stryker.config.json`.

The summary gives each module's mutation score and groups surviving mutants by source file. For
each survivor, it lists the line and mutator (the kind of change Stryker or PIT made). Open the
module's HTML report to see the changed expression and which tests ran. A survivor may be
equivalent behavior; confirm what the source expression means before adding a test. When it
represents behavior the project relies on, write a test for that behavior and rerun the module's
mutation command.
