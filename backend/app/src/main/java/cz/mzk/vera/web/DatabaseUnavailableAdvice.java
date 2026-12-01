package cz.mzk.vera.web;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// A database connection can recover between requests, so let the caller retry.
@RestControllerAdvice
public final class DatabaseUnavailableAdvice {
    private static final String DETAIL = "VERA is briefly unavailable. Try again in a moment.";

    @ExceptionHandler({DataAccessException.class, org.jooq.exception.DataAccessException.class})
    ResponseEntity<?> databaseFailure(RuntimeException failure) {
        if (!isUnavailable(failure)) throw failure;
        var problem = Problems.response(503, DETAIL, "unavailable", null);
        return ResponseEntity.status(503).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .header("Retry-After", "5").body(problem.getBody());
    }

    // A filter that reads the database runs before any controller advice, so it answers the same itself.
    public static void write(HttpServletResponse response) throws IOException {
        response.setStatus(503);
        response.setHeader("Retry-After", "5");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"type\":\"https://vera.mzk.cz/problems/unavailable\",\"title\":\"Unavailable\","
                + "\"status\":503,\"detail\":\"" + DETAIL + "\",\"code\":\"unavailable\"}");
    }

    public static boolean isUnavailable(Throwable failure) {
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
