@org.springframework.modulith.ApplicationModule(allowedDependencies = { "ids",
    "web", "session", "db :: tables", "events", "pluginhost", "jobs"
})
// B9. Login discovery and session read endpoints.
package cz.mzk.vera.login;
