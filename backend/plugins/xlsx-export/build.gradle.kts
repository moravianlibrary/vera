plugins { `java-library` }
dependencies {
    compileOnly(project(":plugin-api"))
    testImplementation(project(":plugin-api"))
    // Only to read the workbooks back: the plugin itself writes them with the JDK.
    testImplementation("org.apache.poi:poi-ooxml:6.0.0")
    testImplementation(libs.junit.jupiter)
}
tasks.withType<Test>().configureEach { useJUnitPlatform() }
