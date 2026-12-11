@org.springframework.modulith.ApplicationModule(allowedDependencies = { "ids",
    "db :: tables", "session", "access", "web", "pluginhost", "jobs", "documents",
    "iterations", "proposals", "requests", "events", "telemetry"
})
// ENT-run, ENT-schedule; the Tasks acts; PLG-run-items; B5, B9.
package cz.mzk.vera.tasks;
