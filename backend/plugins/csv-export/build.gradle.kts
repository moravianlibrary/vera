plugins { `java-library` }
dependencies { compileOnly(project(":plugin-api")); testImplementation(project(":plugin-api")); testImplementation(libs.junit.jupiter) }
tasks.withType<Test>().configureEach { useJUnitPlatform() }
