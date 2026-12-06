#!/usr/bin/env bash
# Checks that every plugin package is signed, wholly, by the certificate given.
# Usage: tools/release/verify-plugins.sh <cert.pem> <jar>...
set -euo pipefail

cert=$1
shift
expected=$(openssl x509 -in "$cert" -noout -fingerprint -sha256 | cut -d= -f2 | tr -d ':')
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

for jar in "$@"; do
  # Not -strict: it refuses every self-signed certificate, MZK's included. The fingerprint is the check.
  if ! jarsigner -verify "$jar" > "$tmp/verify.txt" 2>&1 || ! grep -q '^jar verified' "$tmp/verify.txt"; then
    echo "$jar: signature does not verify" >&2
    cat "$tmp/verify.txt" >&2
    exit 1
  fi
  if grep -q 'unsigned entries' "$tmp/verify.txt"; then
    echo "$jar: has unsigned entries" >&2
    exit 1
  fi
  signature=$(unzip -Z1 "$jar" | awk '!found && toupper($0) ~ /^META-INF\/[^/]+\.(RSA|EC)$/ { print; found = 1 }')
  test -n "$signature" || { echo "$jar: no signer certificate" >&2; exit 1; }
  unzip -p "$jar" "$signature" > "$tmp/signer.p7"
  openssl pkcs7 -inform DER -in "$tmp/signer.p7" -print_certs -out "$tmp/certs.pem"
  actual=$(openssl x509 -in "$tmp/certs.pem" -noout -fingerprint -sha256 | cut -d= -f2 | tr -d ':')
  if [[ "$actual" != "$expected" ]]; then
    echo "$jar: signed by $actual, expected $expected" >&2
    exit 1
  fi
  echo "$jar: verified ($actual)"
done
