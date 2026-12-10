import java.util.jar.Attributes
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream
import java.util.jar.Manifest

plugins {
    `java-library`
    alias(libs.plugins.spring.boot)
}

val otelAgent = configurations.create("otelAgent")

dependencies {
    implementation(platform(libs.spring.boot.dependencies))
    implementation(project(":app"))
    implementation(project(":domain"))
    implementation(project(":plugin-api"))
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.jdbc)
    implementation(libs.spring.boot.starter.liquibase)
    implementation(libs.spring.boot.starter.jooq)
    compileOnly(libs.jakarta.xml.bind.api)
    implementation(libs.json.schema.validator)
    runtimeOnly(libs.postgresql)
    testImplementation(project(":domain"))
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.boot.starter.webmvc.test)
    testImplementation(libs.spring.boot.resttestclient)
    testImplementation(libs.spring.boot.testcontainers)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.testcontainers.junit)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.opentelemetry.sdk)
    testImplementation(libs.opentelemetry.sdk.testing)
    otelAgent(libs.opentelemetry.agent)
}

tasks.named<JavaExec>("bootRun") {
    val endpoint = providers.environmentVariable("VERA_OTEL_ENDPOINT")
    val extensionJar = project(":otel-extension").tasks.named<Jar>("jar")
    dependsOn(extensionJar)
    doFirst {
        if (endpoint.isPresent && endpoint.get().isNotBlank()) {
            val agent = otelAgent.singleFile
            jvmArgs(
                "-javaagent:${agent.absolutePath}",
                "-Dotel.javaagent.extensions=${extensionJar.get().archiveFile.get().asFile.absolutePath}",
                "-Dotel.service.name=vera-backend",
                "-Dotel.resource.attributes=vera.role=${System.getenv("VERA_ROLE") ?: "all"}",
                "-Dotel.instrumentation.http.server.capture-request-headers=",
                "-Dotel.instrumentation.http.server.capture-response-headers=",
                "-Dotel.instrumentation.jdbc.statement-sanitizer.enabled=true",
                "-Dotel.instrumentation.common.db-statement-sanitizer.enabled=true",
                "-Dotel.instrumentation.logback-appender.enabled=true",
            )
            environment("OTEL_EXPORTER_OTLP_ENDPOINT", endpoint.get())
        }
    }
}


val fakeNames = listOf(
    "oidc-identity", "local-accounts", "aleph-catalog-adapter", "barcode-reader",
    "cover-recognition", "jq-custody", "place-of-publication", "material-type", "kramerius-link",
    "kramerius-registry", "rdcz-registry", "page-count-predictor", "catalog-validity",
    "language-check", "copyright-rule", "priority-first", "shelf-advisor",
    "harvester-periodical-gaps", "harvester-kramerius", "publication-detector", "smtp-mailer", "export-profile",
    "mailgun-mailer", "slack-notifier", "http-webhook", "sftp-drop", "mailto-message",
    "slack-message", "slack-bot-message", "entry-link",
)

val pluginPackages = layout.buildDirectory.dir("plugin-packages")
val packageKey = rootProject.file("testing/src/main/resources/test-plugin-key.p12")
tasks.register("pluginPackages") {
    val sources = listOf(":testing:fakes:catalog-validity", ":testing:fakes:kramerius-registry", ":plugins:jq-custody")
        .map { project(it).tasks.named("jar") }
    dependsOn(sources)
    inputs.files(sources)
    outputs.dir(pluginPackages)
    doLast {
        val outputDir = pluginPackages.get().asFile
        outputDir.mkdirs()
        fun packageJar(source: File?, output: File, version: String?, rules: String? = null) {
            val manifest = Manifest().apply {
                mainAttributes[Attributes.Name.MANIFEST_VERSION] = "1.0"
            }
            JarOutputStream(output.outputStream(), manifest).use { jarOut ->
                if (source != null) {
                    JarFile(source).use { jarIn ->
                        val entries = jarIn.entries()
                        while (entries.hasMoreElements()) {
                            val entry = entries.nextElement()
                            if (entry.name.equals("META-INF/MANIFEST.MF", true)) continue
                            val bytes = jarIn.getInputStream(entry).use { it.readBytes() }
                            val content = if (entry.name == "META-INF/vera-plugin.json") {
                                var text = bytes.decodeToString()
                                if (version != null) {
                                    text = Regex(""""version"\s*:\s*"[^"]+"""")
                                        .replace(text, """"version": "$version"""")
                                }
                                if (rules != null) {
                                    text = Regex(""""rules"\s*:\s*\[.*?\]""", RegexOption.DOT_MATCHES_ALL)
                                        .replace(text) { """"rules": $rules""" }
                                }
                                text = Regex(""""triggers"\s*:\s*\[.*?\]""", RegexOption.DOT_MATCHES_ALL)
                                    .replace(text) {
                                        """"triggers": ["OnIngest", "OnRecordChange", "OnSchedule", "OnDemand"]"""
                                    }
                                text.encodeToByteArray()
                            } else bytes
                            jarOut.putNextEntry(JarEntry(entry.name))
                            jarOut.write(content)
                            jarOut.closeEntry()
                        }
                    }
                } else {
                    jarOut.putNextEntry(JarEntry("META-INF/unknown-package.txt"))
                    jarOut.write("signed package without a VERA descriptor".encodeToByteArray())
                    jarOut.closeEntry()
                }
            }
            val signer = ProcessBuilder("jarsigner", "-keystore", packageKey.absolutePath, "-storetype", "PKCS12",
                "-storepass", "changeit", "-keypass", "changeit", output.absolutePath, "vera-test-plugin")
                .inheritIO().start()
            check(signer.waitFor() == 0) { "jarsigner failed for ${output.name}" }
        }
        val catalog = project(":testing:fakes:catalog-validity").tasks.named<Jar>("jar").get().archiveFile.get().asFile
        val registry = project(":testing:fakes:kramerius-registry").tasks.named<Jar>("jar").get().archiveFile.get().asFile
        packageJar(catalog, outputDir.resolve("catalog-validity-3.1.0.jar"), "3.1.0",
            """[{"code":"R03","label":{"en":"title well-formed","cs":"název má správný tvar"}},{"code":"R07","label":{"en":"publication year resolvable","cs":"rok vydání lze určit"}},{"code":"R11","label":{"en":"extent matches what was delivered","cs":"rozsah odpovídá dodanému dokumentu"},"reads":["page_count"]}]""")
        packageJar(catalog, outputDir.resolve("catalog-validity-3.2.0.jar"), "3.2.0",
            """[{"code":"R03","label":{"en":"title well-formed","cs":"název má správný tvar"}},{"code":"R07","label":{"en":"publication year resolvable","cs":"rok vydání lze určit"}},{"code":"R12","label":{"en":"shelf mark present","cs":"signatura je uvedena"}}]""")
        packageJar(registry, outputDir.resolve("kramerius-registry-1.9.0.jar"), "1.9.0")
        // The real jq-custody as a newer version than the base seed's, to move an instance onto it.
        val custody = project(":plugins:jq-custody").tasks.named<Jar>("jar").get().archiveFile.get().asFile
        packageJar(custody, outputDir.resolve("jq-custody-1.9.0.jar"), "1.9.0")
        packageJar(null, outputDir.resolve("unknown-plugin.jar"), null)
    }
}

// A small generated seed, not in git, of its own so make load cannot change it under the test.
val volumeSeed = tasks.register<Exec>("volumeSeed") {
    val seed = rootDir.resolve("../seeds/volume-test.json")
    // Made again whenever the generator or the base seed changes.
    inputs.dir(rootDir.resolve("../seeds/tools/volume"))
    inputs.file(rootDir.resolve("../seeds/tools/seed-volume.ts"))
    inputs.file(rootDir.resolve("../seeds/base.json"))
    outputs.file(seed)
    workingDir(rootDir.resolve(".."))
    // A small one: the reset is checked, not its speed (make load generates each scale).
    commandLine("bun", "seeds/tools/seed-volume.ts", "--seed", "1", "--scale", "0.01", "--out",
        "seeds/volume-test.json")
}

tasks.named<Test>("test") {
    dependsOn("pluginPackages", ":plugins:packages", volumeSeed)
    systemProperty("vera.plugin.packages", project(":plugins").layout.buildDirectory.dir("packages")
        .get().asFile.absolutePath)
}

tasks.named<ProcessResources>("processResources") {
    fakeNames.forEach { name ->
        val fakeJar = project(":testing:fakes:$name").tasks.named("jar")
        dependsOn(fakeJar)
        from(fakeJar) {
            into("fakes")
            rename { "$name.jar" }
        }
    }
    val jqRestriction = project(":plugins:jq-restriction").tasks.named<Jar>("jar")
    dependsOn(jqRestriction)
    from(jqRestriction) {
        into("fakes")
        rename { "jq-restriction.jar" }
    }
}

// make journeys-up runs the boot jar outside Gradle, with the toolchain's java.
tasks.register("javaLauncher") {
    val launcher = javaToolchains.launcherFor(java.toolchain)
    doLast { println(launcher.get().executablePath.asFile.absolutePath) }
}
