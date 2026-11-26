allprojects {
    group = "cz.mzk.vera"
    version = "0.1.0-SNAPSHOT"
}

subprojects {
    plugins.withId("java") {
        extensions.configure<JavaPluginExtension> {
            toolchain.languageVersion.set(JavaLanguageVersion.of(25))
        }

        tasks.withType<JavaCompile>().configureEach {
            options.compilerArgs.addAll(listOf("-parameters", "-Xlint:all", "-Werror"))
            options.encoding = "UTF-8"
        }

        tasks.withType<Test>().configureEach {
            useJUnitPlatform()
            environment("VERA_CONTRACT_DIR", rootDir.resolve("../contract").absolutePath)
            environment("VERA_SEEDS_DIR", rootDir.resolve("../seeds").absolutePath)
            // Each test class starts its own database, so no context is ever reused by another
            // class; caching Spring's default 32 of them only fills the heap.
            systemProperty("spring.test.context.cache.maxSize", "2")
            // Memory still grows a little with each test class started in one JVM; at Gradle's
            // default 512 MB the suite ran out at about fifty classes.
            maxHeapSize = "1g"
            // Test classes are independent (each starts its own database on a random port), so
            // they run in parallel JVMs: 2 by default, more with -Pvera.testForks=N on a machine
            // with memory to spare (each fork takes about 1 GB and its database containers).
            maxParallelForks = (findProperty("vera.testForks") as String?)?.toInt() ?: 2
            // Each fork unpacks plugins into its own cache, so two never write the same file.
            systemProperty("vera.plugins.cache-dir",
                layout.buildDirectory.dir("plugin-cache").get().asFile.absolutePath + "/\${org.gradle.test.worker}")
        }
        tasks.withType<JavaExec>().configureEach {
            if (name == "bootRun") {
                environment("VERA_CONTRACT_DIR", rootDir.resolve("../contract").absolutePath)
                environment("VERA_SEEDS_DIR", rootDir.resolve("../seeds").absolutePath)
            }
        }
    }
}
