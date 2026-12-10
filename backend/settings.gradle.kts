pluginManagement {
    repositories {
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "vera-backend"

include("plugin-api", "domain", "app", "testing", "otel-extension", "plugins", "plugins:mailto-message",
    "plugins:local-accounts", "plugins:entry-link", "plugins:material-type", "plugins:shelf-mark-to-size",
    "plugins:jq-custody", "plugins:jq-restriction", "plugins:oidc-identity", "plugins:priority-then-mix", "plugins:aleph-oai-catalog-adapter",
    "plugins:kramerius-registry", "plugins:kramerius-link", "plugins:kramerius-publication-detector",
    "plugins:rdcz-registry", "plugins:marc-comparator", "plugins:smtp-mailer",
    "plugins:csv-export", "plugins:xlsx-export",
    "plugins:examples:webhook-delivery",
    "testing:fakes:oidc-identity", "testing:fakes:local-accounts",
    "testing:fakes:aleph-catalog-adapter", "testing:fakes:barcode-reader",
    "testing:fakes:cover-recognition", "testing:fakes:jq-custody",
    "testing:fakes:place-of-publication", "testing:fakes:material-type",
    "testing:fakes:kramerius-registry", "testing:fakes:rdcz-registry",
    "testing:fakes:page-count-predictor", "testing:fakes:catalog-validity",
    "testing:fakes:language-check", "testing:fakes:copyright-rule",
    "testing:fakes:priority-first", "testing:fakes:shelf-advisor",
    "testing:fakes:harvester-periodical-gaps", "testing:fakes:harvester-kramerius",
    "testing:fakes:publication-detector", "testing:fakes:smtp-mailer", "testing:fakes:mailgun-mailer",
    "testing:fakes:slack-notifier", "testing:fakes:http-webhook", "testing:fakes:sftp-drop",
    "testing:fakes:kramerius-link", "testing:fakes:mailto-message", "testing:fakes:slack-message", "testing:fakes:slack-bot-message",
    "testing:fakes:entry-link", "testing:fakes:export-profile")
