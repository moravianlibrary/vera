package cz.mzk.vera.testing.control;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Throws through the servlet error path for the problem response test. */
@RestController
@ConditionalOnProperty(name = "vera.test.error-route", havingValue = "true")
class UnhandledRequestController {
    @GetMapping(value = "/api/tasks/{runId}", headers = "X-Test-Error")
    Object fail() {
        throw new IllegalStateException("private exception detail");
    }
}
