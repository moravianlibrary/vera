package cz.mzk.vera.web;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Keep container and forwarded failures inside the API problem shape.
@RestController
final class ProblemErrorController implements ErrorController {
    private static final Logger LOGGER = LoggerFactory.getLogger(ProblemErrorController.class);

    @RequestMapping("/error")
    ResponseEntity<?> error(HttpServletRequest request) {
        Object statusValue = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int status = statusValue instanceof Integer value && value >= 400 && value <= 599 ? value : 500;
        Object failure = request.getAttribute(RequestDispatcher.ERROR_EXCEPTION);
        if (failure instanceof Throwable throwable) {
            LOGGER.error("Unhandled request failure", throwable);
        }
        return Problems.response(status, status >= 500 ? "The server could not complete the request." : "The request could not be accepted.");
    }
}
