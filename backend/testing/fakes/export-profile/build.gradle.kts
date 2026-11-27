plugins { `java-library` }
dependencies {
    compileOnly(project(":plugin-api"))
    testImplementation(project(":plugin-api"))
    testImplementation(platform(libs.spring.boot.dependencies))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
tasks.withType<Test>().configureEach { useJUnitPlatform() }
