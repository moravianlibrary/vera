# API fuzzing

`make fuzz` runs a short [Schemathesis](https://schemathesis.readthedocs.io/) test against the
testing backend using the generated `contract/openapi.json`. It exercises the API as a reader, a
curator and an administrator, resetting to the base seed before each role. Mutating API operations
are included. The checks look for server errors, responses outside their schemas, undocumented
status codes and undocumented content types. `/_engine/*` and logout are excluded.

The runner uses the pinned `schemathesis/schemathesis:4.33.2` Docker image. It uses a testing
backend already answering on `BACKEND_PORT`, or starts one on a free port when no port is given.
It never chooses port 8081. A chosen existing backend must be the testing backend because the run
resets it to the base seed. Docker, curl and Python 3 are required. Results are written to
`tools/fuzz/out/<UTC date>/<role>/`, which is ignored by git.

```sh
make fuzz
make fuzz MODE=long
BACKEND_PORT=8082 make fuzz
```

Quick mode caps generated examples at five per operation. Long mode raises that cap to 100 for
nightly runs. The runner records Schemathesis's HTML and JUnit reports, its complete console log,
and a summary in each role's directory. For each finding, identify the operation and failed check
in the report, then use Schemathesis's printed `curl` request to reproduce it against the same
backend after resetting the base seed and opening that role's session. A finding is a report about
VERA's behavior; investigate it separately rather than changing the fuzzing checks to accept it.
