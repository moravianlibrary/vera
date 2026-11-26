#!/bin/sh
# A local installation's own instances, made as the first administrator once the API answers:
# the MZK Keycloak (local) Identity instance, and the Mail server pointed at Mailpit and enabled.
# Run by the Helm job vera-local-instances and by the Compose service local-instances.
# Needs curl and jq, and VERA_API, KEYCLOAK_ISSUER, MAILPIT_HOST, OIDC_CLIENT_SECRET,
# VERA_FIRST_ADMIN_EMAIL and VERA_FIRST_ADMIN_PASSWORD.
set -eu

api="$VERA_API"
until curl -fsS "${api%/api}/actuator/health" >/dev/null; do sleep 3; done
# VERA's session cookie is Secure, which curl keeps off plain HTTP: send it by hand.
session=$(curl -fsS -D - -o /dev/null -H 'content-type: application/json' \
  -d "$(jq -n --arg u "$VERA_FIRST_ADMIN_EMAIL" --arg p "$VERA_FIRST_ADMIN_PASSWORD" '{username:$u,password:$p}')" \
  "${api}/login/ff000010-0000-7000-8000-95c374429e5c" | sed -n 's/^[Ss]et-[Cc]ookie: \(vera_session=[^;]*\).*/\1/p')
test -n "$session"
printf 'cookie: %s\n' "$session" > /tmp/cookie
# The installation's roles and Mail server instance have fixed ids (seeds/installation.json).
if curl -fsS -H @/tmp/cookie "${api}/plugins" \
  | jq -e '.instances[] | select(.names.en == "MZK Keycloak (local)")' >/dev/null; then
  echo "The local instances exist already."
  exit 0
fi
oidc_id=$(curl -fsS -H @/tmp/cookie "${api}/plugins" \
  | jq -r '.implementations[] | select(.descriptorId == "cz.mzk.vera.oidc-identity") | .id')
test -n "$oidc_id"
jq -n --arg impl "$oidc_id" --arg secret "$OIDC_CLIENT_SECRET" --arg issuer "$KEYCLOAK_ISSUER" '{
  implementationId: $impl,
  names: {en: "MZK Keycloak (local)", cs: "MZK Keycloak (lokální)"},
  configuration: {issuer: $issuer, client: "vera", client_secret: $secret, groups_claim: "groups"},
  linkedCategoryId: null,
  settings: {kind: "Identity", label: "Log in with MZK account", order: 2,
    userIdClaim: "preferred_username", defaultRoleId: null, matchByEmail: false,
    mappings: [
      {claim: "group mzk-staff", roleId: "staff"},
      {claim: "group mzk-curators", roleId: "curator"},
      {claim: "group mzk-digitization", roleId: "dig-curator"}]}}' > /tmp/oidc.json
curl -fsS -H @/tmp/cookie -H 'content-type: application/json' -d @/tmp/oidc.json \
  "${api}/plugin-instances" -o /dev/null
# The instance list carries no configuration; the Plugins index does.
mail=$(curl -fsS -H @/tmp/cookie "${api}/plugins" \
  | jq -c '.instances[] | select(.id == "ff000010-0000-7000-8000-de3bf745b4bf")')
test -n "$mail"
printf '%s' "$mail" | jq -c --arg host "$MAILPIT_HOST" \
  '{names, configuration: (.configuration + {host: $host, port: "1025", from: "vera@localhost", tls: "none"}),
    linkedCategoryId, settings}' > /tmp/mail.json
curl -fsS -H @/tmp/cookie -H 'content-type: application/json' -X PUT -d @/tmp/mail.json \
  "${api}/plugin-instances/ff000010-0000-7000-8000-de3bf745b4bf" -o /dev/null
curl -fsS -H @/tmp/cookie -H 'content-type: application/json' -X POST -d '{}' \
  "${api}/plugin-instances/ff000010-0000-7000-8000-de3bf745b4bf/enable" -o /dev/null
