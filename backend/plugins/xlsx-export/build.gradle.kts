plugins { `java-library` }
dependencies {
    compileOnly(project(":plugin-api"))
    implementation("org.apache.poi:poi-ooxml:6.0.0")
    testImplementation(project(":plugin-api"))
    testImplementation(libs.junit.jupiter)
}
tasks.withType<Test>().configureEach { useJUnitPlatform() }
