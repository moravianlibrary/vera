package cz.mzk.vera.web;

import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// A database connection can recover between requests, so let the caller retry.
@RestControllerAdvice
final class DatabaseUnavailableAdvice {
    @ExceptionHandler({DataAccessException.class, org.jooq.exception.DataAccessException.class})
    ResponseEntity<?> databaseFailure(RuntimeException failure) {
        if (!isUnavailable(failure)) throw failure;
        var problem = Problems.response(503, "VERA is briefly unavailable. Try again in a moment.",
                "unavailable", null);
        return ResponseEntity.status(503).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .header("Retry-After", "5").body(problem.getBody());
    }

    private boolean isUnavailable(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLTransientConnectionException) return true;
            if (cause instanceof SQLException sql) {
                String state = sql.getSQLState();
                // 08 connection, 53 insufficient resources (disk full, out of memory or connections),
                // 55P03 lock timeout, 57014 statement timeout.
                if (state != null && (state.startsWith("08") || state.startsWith("53") || state.equals("55P03")
                        || state.equals("57014"))) {
                    return true;
                }
            }
        }
        return false;
    }
}
