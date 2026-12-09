# VERA documentation

VERA decides **what gets digitized next**, and keeps track of why. These documents say what it
does, for whom, and why it was built that way. The shape of the documentation is settled in
[structure](structure.md).

## Who reads what

| You are | Start with |
|---|---|
| Anyone new to VERA | [entities](reference/model/entities.md), then the [glossary](glossary.md) |
| Library administrator | [INSTALLATION.md](../INSTALLATION.md) |
| Developer | [developer documentation](develop/) |
| Writing a plugin | [Writing a plugin](develop/writing-a-plugin.md), then the [plugin API](reference/integrations/plugin-api.md) |
| Deciding how VERA should behave | the [reference](reference/README.md), the [ledger](ledger.md), the [decisions](decisions/README.md) |
| Testing VERA | the [user journeys](user-journeys/README.md) |
| An AI agent | [AGENTS.md](AGENTS.md) |

The user and admin guides are published with the release.

## What is where

| | |
|---|---|
| [reference/](reference/README.md) | every rule, once, under a stable ID: the model, lifecycles, planning, access, integrations, UI |
| [ledger.md](ledger.md) | where the reference and the code disagree, and the questions waiting for a decision |
| [glossary.md](glossary.md) | every domain term, in English and Czech |
| [decisions/](decisions/README.md) | the larger choices, `DEC-0001` on, with what was rejected |
| [user-journeys/](user-journeys/README.md) | what each role does, step by step, citing the rules; they become the acceptance tests |
| [develop/](develop/) | developer documentation |
| [tools/](tools/docs.ts) | `make docs` writes the generated tables; `make docs-check` checks IDs, links and tables |

