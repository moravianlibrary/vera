# Releasing VERA

This guide is for Moravian Library maintainers. Release signing credentials never enter the
repository.

## The signing key

The PKCS12 keystore is stored as base64 in `pass` at `mzk/vera/plugin-signing/keystore`; its
password is at `mzk/vera/plugin-signing/password`. The committed public certificate is
`deploy/certificates/vera-plugins.pem`. Read its SHA-256 fingerprint with:

```sh
openssl x509 -noout -fingerprint -sha256 -in deploy/certificates/vera-plugins.pem
```

It was created with:

```sh
keytool -genkeypair -alias vera-plugins -keyalg RSA -keysize 4096 -validity 3650 \
  -dname "CN=VERA plugins, O=Moravská zemská knihovna v Brně, C=CZ" -storetype PKCS12
```

Generate the password with `pass generate -n mzk/vera/plugin-signing/password 32` and store the
keystore with `base64 -w0 keystore.p12 | pass insert -m mzk/vera/plugin-signing/keystore`.
Keep a second recipient or vault copy of the credentials. Never commit the `.p12` file.

## Cutting a release

1. Run full verification: backend, client, `make test`, replay, journeys and `make check`.
2. Run `make set-version VERSION=x.y.z` and `make version-check`.
3. Add the release notes under the new version heading in `CHANGELOG.md`.
4. Create a signed `chore(release): x.y.z` commit.
5. Run `make release-signed`, then `make release-assets`.
6. Log in to the MZK-internal registry with `docker login`, then run
   `make images-push REGISTRY=registry.gitlab.mzk.cz/osdd/vera`.
7. In a checkout of the `gh-pages` branch, run `make chart-pages PAGES=<path>`,
   `make maven-pages PAGES=<path>` and `make guide-pages PAGES=<path>`, then review and sign a
   commit containing the chart, index, Maven repository and user guide files. Helm users add `https://moravianlibrary.github.io/vera/charts` as the
   repository.
8. Create the signed tag with `git tag -s vx.y.z -m "VERA x.y.z"`.
9. Only then push the release branch, tag and `gh-pages`, and create the release with
   `gh release create vx.y.z dist/assets/* --notes-file <the CHANGELOG section>`.

The release targets do not push Git refs, create tags or create a GitHub release.

## Another library's build

Build with that library's own key through `VERA_PLUGIN_KEYSTORE`. The resulting image trusts that
certificate by itself; configure `VERA_PLUGIN_TRUSTED_CERTIFICATES` only to add other signers.
