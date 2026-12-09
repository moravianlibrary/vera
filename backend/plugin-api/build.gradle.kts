plugins {
    `java-library`
    `maven-publish`
}

java {
    withSourcesJar()
    withJavadocJar()
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            pom {
                name.set("VERA plugin API")
                description.set("The public API for VERA plugins")
                url.set("https://github.com/moravianlibrary/vera")
                licenses {
                    license {
                        name.set("GNU General Public License, version 3 or later")
                        url.set("https://www.gnu.org/licenses/gpl-3.0-standalone.html")
                        distribution.set("repo")
                    }
                }
                scm {
                    url.set("https://github.com/moravianlibrary/vera")
                    connection.set("scm:git:https://github.com/moravianlibrary/vera.git")
                    developerConnection.set("scm:git:ssh://git@github.com/moravianlibrary/vera.git")
                }
                developers {
                    developer {
                        id.set("moravianlibrary")
                        name.set("Moravian Library")
                        url.set("https://www.mzk.cz/")
                    }
                }
            }
        }
    }
    repositories {
        maven {
            name = "pages"
            url = uri(providers.gradleProperty("mavenPagesDir").orNull
                ?: layout.buildDirectory.dir("maven-pages").get().asFile)
        }
    }
}

dependencies {
    testImplementation(platform(libs.spring.boot.dependencies))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
