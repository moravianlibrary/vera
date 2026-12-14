# Writing a plugin

This guide is for a Java developer who has not worked in VERA's code. A plugin adds one kind of
work to VERA: the kind names the job, an implementation is the code, a version is one compatible
package of that code, and an instance is one configured use of a version. The contract is the
stable boundary between VERA and the code. Start with the [plugin contract](../reference/integrations/plugin-api.md)
and its `PLG-*` rules; this guide shows how to build a package that follows them.

## Choose where the code lives

Inside this repository, put a plugin at `backend/plugins/<name>`. The shipped modules are listed
in `backend/settings.gradle.kts`; `backend/plugins/build.gradle.kts` builds and signs their jars,
and `backend/plugins`' Gradle settings include each module. This route shares the repository's
Java toolchain, dependencies and tests.

Outside the repository, make an ordinary Gradle Java project and depend on the published plugin
API. It has no runtime dependencies. Add the GitHub Pages Maven repository and use the API as a
`provided` dependency (Gradle's `compileOnly`):

```kotlin
repositories { maven { url = uri("https://moravianlibrary.github.io/vera/maven") } }
dependencies { compileOnly("cz.mzk.vera:plugin-api:<VERSION>") }
```

For Maven, add the same repository and a `provided` dependency:

```xml
<repository>
  <id>vera</id>
  <url>https://moravianlibrary.github.io/vera/maven</url>
</repository>
<dependency>
  <groupId>cz.mzk.vera</groupId>
  <artifactId>plugin-api</artifactId>
  <version>&lt;VERSION&gt;</version>
  <scope>provided</scope>
</dependency>
```

To try an unreleased API, build it from a checkout with `cd backend && ./gradlew :plugin-api:jar`
and use that jar as a `compileOnly` dependency. The example below shows both routes.

## Describe the package

Every package contains `META-INF/vera-plugin.json`. The generated
[JSON Schema](../../contract/plugin/vera-plugin.schema.json) is authoritative; its source is the
domain descriptor schema, and `make plugin-schema` writes the generated file.

The descriptor's top-level keys are:

- `implementation`: stable implementation identifier, in reverse-domain form.
- `version`: this implementation's version. Publish a new version when its package changes.
- `contractVersion`: the plugin API contract version it requires.
- `instances` (optional): `max` limits how many instances VERA may create for this implementation.
- `triggers`: the events on which VERA may run an instance, such as `OnEvent`.
- `declares`: the implementation's capabilities and defaults. `properties` describes supplied
  properties and their tiers; `rules` describes rule codes, localized labels and read properties;
  `identifierTypes` names identifier types; `rawStates` maps registry values to states and marks
  existing copies; `operations` lists optional interface operations. `agent` describes a
  harvester's name and entry point, `generatorClass` its list-generator class, `channelInterface`
  the delivery channel interface, and `takesFiles` whether it accepts attachments. `exportRecords`
  lists which record sets an export profile accepts; `loginEntry` selects a form or redirect entry for an identity plugin;
  `personReach` says whether a delivery channel reaches a person by email or an identity claim.
  Keep irrelevant declarations empty or null as the schema specifies.
- `configFields`: the settings shown when an administrator configures an instance. Every field has
  a `key`, `isRequired`, `isSecret`, and `label` and `help` language maps. Include English and Czech
  labels and help in shipped packages; help should include an example. A secret is kept out of
  browser responses, and a blank secret on save retains its stored value.

Configuration field `type` may be `text`, `number`, `boolean`, `choice`, `reference`, `table` or
`jq`. A `choice` supplies localized `options` (`value` and `label`). A `reference` says which
category, plugin instance, custody, role or export field it points to, and may narrow a plugin
instance by kind. A `table` has labeled columns with supported scalar or reference types; a column
may suggest document types. A `jq` field names its input, currently `custody`. Text, number and
boolean are the other scalar fields. Use `isSecret` for credentials; do not put credentials in
ordinary text configuration. The schema defines optional keys and valid combinations.

## Implement the kind

The Java interfaces live under
[`backend/plugin-api/src/main/java/cz/mzk/vera/plugin/`](../../backend/plugin-api/src/main/java/cz/mzk/vera/plugin/).
Implement the interface for your kind, such as `deliverychannel.DeliveryChannel`. VERA finds the
kind from the single service file `META-INF/services/<fully-qualified-interface>` in the jar; the
file contains the implementation class name. It then loads that provider with the class loader for
the plugin version.

Each call receives a `PluginContext`: the instance ID, configuration, secrets, logger, clock,
`localPasswords()` for the scoped local-account check, and `http()`. Use `PluginHttp` for outside
requests; VERA applies the instance timeout, tracing, session, pacing and backoff rules. Do not
open a separate network client. Cursor operations receive and return their cursor in the typed
input and answer. A mirrored catalog uses the catalog API's mirror interfaces. The context does
not grant database access or access to another plugin.

Return the answer type the interface requires. `PluginUnavailable` means an outside service did
not answer and VERA may retry. A kind-specific refusal (for example
`DeliveryChannelRefused` with `RECIPIENT_REJECTED`) means the request was answered but cannot be
completed; it is not retried. Throwing an unrelated exception is treated as a plugin fault and an
unavailable outcome. Implement `ConfigurationCheck` when a saved value needs semantic validation:
`check` receives the saved non-secret values and returns localized errors by field. This check is
offline; use it for things like an HTTPS URL's shape, not whether the remote server responds.
See [PLG-config-check](../reference/integrations/plugin-api.md#plg-config-check).

## Worked example: webhook delivery

[`backend/plugins/examples/webhook-delivery/`](../../backend/plugins/examples/webhook-delivery/)
contains a minimal Delivery channel. It POSTs the hook payload as JSON to a configured HTTPS URL
through `PluginHttp`, checks the URL on save, and tests the JSON request with a fake HTTP client.
It is an example, not a supported plugin. It is compiled and tested with the repository but is
excluded from shipped packages, images, installation seeds and `make plugins` signing.

The descriptor and service registration are in `src/main/resources`; the implementation is in
`src/main/java`; its unit test is in `src/test/java`. In the repository, run its tests with:

```sh
cd backend
./gradlew :plugins:examples:webhook-delivery:test
```

To try it as an outside project, build the API jar and copy the example's `src/main` into a
scratch Gradle project:

```sh
mkdir -p /tmp/vera-webhook-example
cp -R backend/plugins/examples/webhook-delivery/src /tmp/vera-webhook-example/
```

Create these two Gradle files in `/tmp/vera-webhook-example`:

```sh
cat > /tmp/vera-webhook-example/settings.gradle.kts <<'EOF'
rootProject.name = "webhook-delivery"
EOF
cat > /tmp/vera-webhook-example/build.gradle.kts <<'EOF'
plugins { java }
java {
    toolchain { languageVersion = JavaLanguageVersion.of(25) }
}
repositories {
    maven { url = uri("https://moravianlibrary.github.io/vera/maven") }
    mavenCentral()
}
dependencies { compileOnly("cz.mzk.vera:plugin-api:<VERSION>") }
EOF
```

Build it with the Gradle wrapper from the checkout. To try the unreleased API, replace the
published dependency above with `compileOnly(files(providers.gradleProperty("pluginApiJar").get()))`
and point it at the API jar:

```sh
cd backend
./gradlew -p /tmp/vera-webhook-example assemble \
  -PpluginApiJar="$PWD/plugin-api/build/libs/plugin-api-$(cat ../VERSION).jar"
```

The produced `build/libs/webhook-delivery.jar` contains the descriptor, service file and
implementation. Sign and verify this scratch artifact with a throwaway PKCS12 key (the real
deployment key must be handled privately):

```sh
keytool -genkeypair -alias webhook-test -keyalg RSA -keysize 2048 -validity 2 \
  -dname "CN=VERA webhook example" -storetype PKCS12 \
  -keystore /tmp/vera-webhook-example/test.p12 -storepass changeit -keypass changeit -noprompt
jarsigner -keystore /tmp/vera-webhook-example/test.p12 -storetype PKCS12 \
  -storepass changeit -keypass changeit \
  -signedjar /tmp/vera-webhook-example/build/libs/webhook-delivery-signed.jar \
  /tmp/vera-webhook-example/build/libs/webhook-delivery.jar webhook-test
jarsigner -verify /tmp/vera-webhook-example/build/libs/webhook-delivery-signed.jar
keytool -exportcert -rfc -keystore /tmp/vera-webhook-example/test.p12 \
  -storetype PKCS12 -storepass changeit -alias webhook-test \
  -file /tmp/vera-webhook-example/test.pem
```

In this walkthrough, Gradle reported `BUILD SUCCESSFUL`, `jarsigner` reported `jar signed.` and
`jar verified.` The verifier warned that the throwaway certificate is self-signed, expires in two
days and has no timestamp; those warnings are expected for this disposable test key.

Before trying a
package in a local VERA, test the code and descriptor without a running stack. The repository's
unit tests exercise the interface with a fake context; [`fakes.md`](fakes.md) describes the
engine's recorded plugin and test fakes. For a full integration check, upload the signed package
to a local VERA instance and exercise both sending and its test operation. Do not enable the test
key in a real deployment.

## Build and sign

Build the package jar with Gradle. Sign it with a deployment-controlled PKCS12 keystore and alias,
using the `jarsigner` form shown in the scratch walkthrough. Keep the keystore and passwords
private. Export the public certificate in PEM format with `keytool -exportcert -rfc` and give
`library-plugins.pem` to the deployment administrator.

They configure
`VERA_PLUGIN_TRUSTED_CERTIFICATES` or Helm `trustedCertificates` with the certificate bundle.
The repository's public test key is only for local experiments; trying it requires
`VERA_PLUGIN_ALLOW_TEST_KEY=true`. Never use the test key in a deployment.

## Install and upgrade

An administrator uploads a package with **Upload plugin code…**. VERA reads the descriptor and
shows what the version declares before installing it; uploading code does not move existing
instances. To upgrade, upload the new package, review its declaration changes, then use **Move to
v…** on each instance that should use the new version. Instances keep compatible choices, take
defaults for new declarations and drop retired ones. A different contract major means the VERA
release does not implement that contract and cannot run the package. The administrator-facing
setup steps are in [Setting VERA up](../../INSTALLATION.md#8-setting-vera-up), and the certificate
handoff is in [Plugin signing](../../INSTALLATION.md#plugin-signing).
The [plugin rules](../reference/integrations/plugins.md#plg-upload) describe upload and upgrade
behavior.

## Before handing it to a library

- Confirm the descriptor matches the implementation, passes the generated schema and declares
  only supported capabilities.
- Test answers, refusals, unavailable services, bad configuration, secrets and timeouts.
- Confirm every outbound request uses `PluginHttp` and the instance configuration is safe to log.
- Build the jar, sign it with the library's key, verify the signature, and deliver the public
  certificate through the deployment administrator.
- Give the administrator the package version, required contract version, configuration examples,
  upgrade notes and a way to contact its maintainer.
