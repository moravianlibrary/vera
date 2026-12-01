package cz.mzk.vera.access;

import cz.mzk.vera.web.Problems;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

public record ActResult(int status, String detail, String code, Object body) {
    public static ActResult ok(Object body) {
        return new ActResult(200, null, null, body);
    }

    public static ActResult created(Object body) {
        return new ActResult(201, null, null, body);
    }

    public static ActResult noContent() {
        return new ActResult(204, null, null, null);
    }

    public static ActResult refused(int status, String detail, String code) {
        return new ActResult(status, detail, code, null);
    }

    // A refusal naming the fields it rejected, each as a problem error.
    public static ActResult refused(int status, String detail, String code, List<?> errors) {
        return new ActResult(status, detail, code, List.copyOf(errors));
    }

    public static ActResult unknown(String what) {
        return refused(404, "No such " + what, "not_found");
    }

    public static ActResult nameTaken(String name) {
        return refused(409, "There is already one called " + name, "access.name_taken");
    }

    public static ResponseEntity<?> answer(ActResult result) {
        if (result.status() == 204) {
            return ResponseEntity.noContent().build();
        }
        if (result.detail() != null) {
            return Problems.response(result.status(), result.detail(), result.code(),
                    result.body() instanceof List<?> errors ? errors : null);
        }
        return ResponseEntity.status(result.status()).body(result.body());
    }
}
