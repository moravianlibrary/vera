@org.springframework.modulith.ApplicationModule(allowedDependencies = { "ids",
    "access", "db :: tables", "documents", "events", "iterations", "jobs", "listing", "session", "web"
})
// PLAN-counting; B9. Stored intentions and mixes for list and project reads.
package cz.mzk.vera.intentions;
