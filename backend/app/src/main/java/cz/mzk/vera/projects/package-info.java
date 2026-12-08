@org.springframework.modulith.ApplicationModule(allowedDependencies = { "ids",
    "db :: tables", "web", "session", "access", "intentions", "documents", "requests", "iterations", "events", "listing"
})
// VIEW-projects; PROJECT-review: serve the overview and detail from stored project data.
package cz.mzk.vera.projects;
