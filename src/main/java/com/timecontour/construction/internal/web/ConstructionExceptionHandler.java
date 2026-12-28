package com.timecontour.construction.internal.web;

import com.timecontour.construction.internal.application.ConstructionConflictException;
import com.timecontour.construction.internal.application.ConstructionForbiddenException;
import com.timecontour.construction.internal.application.ConstructionNotFoundException;
import com.timecontour.construction.internal.application.ConstructionValidationException;
import com.timecontour.construction.internal.domain.ConstructionRuleViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(basePackages = "com.timecontour.construction.internal.web")
public class ConstructionExceptionHandler {

    @ExceptionHandler(ConstructionNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(ConstructionNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(ConstructionForbiddenException.class)
    public ResponseEntity<ProblemDetail> handleForbidden(ConstructionForbiddenException exception) {
        return problem(HttpStatus.FORBIDDEN, exception.getMessage());
    }

    @ExceptionHandler(ConstructionValidationException.class)
    public ResponseEntity<ProblemDetail> handleValidation(ConstructionValidationException exception) {
        return problem(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(ConstructionRuleViolationException.class)
    public ResponseEntity<ProblemDetail> handleDomainRuleViolation(ConstructionRuleViolationException exception) {
        return problem(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler({
            ConstructionConflictException.class,
            ObjectOptimisticLockingFailureException.class,
            DataIntegrityViolationException.class
    })
    public ResponseEntity<ProblemDetail> handleConflict(RuntimeException exception) {
        String detail = exception instanceof ConstructionConflictException
                ? exception.getMessage()
                : "Данные были изменены параллельно или нарушено ограничение целостности. Обновите страницу и повторите действие.";
        return problem(HttpStatus.CONFLICT, detail);
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatus status, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(status.getReasonPhrase());
        return ResponseEntity.status(status).body(problem);
    }
}
