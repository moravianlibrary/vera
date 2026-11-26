@org.springframework.modulith.ApplicationModule(allowedDependencies = { "ids",
    "db :: tables", "pluginhost", "documents", "listing", "session", "access", "events", "web", "ingest"
})
// BK3; ACCESS-custody-by-plugins.
package cz.mzk.vera.requests;
