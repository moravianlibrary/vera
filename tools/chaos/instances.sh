#!/bin/sh
# Create the proxy routes and configure recorded Aleph instances through VERA's admin API.
set -eu
entry=$(curl -fsS "$VERA_API/login" | jq -r '.[] | select(.entry == "form") | .instanceId' | head -n 1)
curl -fsS -c /tmp/cookies -H 'content-type: application/json' \
  -d "{\"username\":\"$VERA_FIRST_ADMIN_EMAIL\",\"password\":\"$VERA_FIRST_ADMIN_PASSWORD\"}" \
  "$VERA_API/login/$entry" >/dev/null
for instance in ff000010-0000-7000-8000-b01a92d31ac7 ff000010-0000-7000-8000-f47ae49c80f9; do
  current=$(curl -fsS -b /tmp/cookies "$VERA_API/plugin-instances/$instance")
  draft=$(printf '%s' "$current" | jq --arg url "$CATALOG_URL" '{names, configuration: (.configuration + {oai_url: $url}), settings, catalogBases, requestLimit, policy}')
  curl -fsS -b /tmp/cookies -X PUT -H 'content-type: application/json' -d "$draft" \
    "$VERA_API/plugin-instances/$instance" >/dev/null
done
instances=$(curl -fsS -b /tmp/cookies "$VERA_API/plugin-instances")
printf '%s' "$instances" | jq -c '.[] | select(.implementationId == "cz.mzk.vera.kramerius-registry")' | while read -r current; do
  instance=$(printf '%s' "$current" | jq -r '.id')
  draft=$(printf '%s' "$current" | jq --arg url "$KRAMERIUS_URL" '{names, configuration: (.configuration + {api_url: $url, client_url: "http://kramerius.local/view", timeout: "2s"}), settings, catalogBases, requestLimit, policy}')
  curl -fsS -b /tmp/cookies -X PUT -H 'content-type: application/json' -d "$draft" "$VERA_API/plugin-instances/$instance" >/dev/null
done
