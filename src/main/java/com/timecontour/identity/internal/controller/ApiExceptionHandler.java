package com.timecontour.identity.internal.controller;

import com.timecontour.identity.internal.service.exception.AccountException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiExceptionHandler {

    /**
     * Finds or creates a demonstration account.
     */
    @ExceptionHandler(AccountException.class)
    ResponseEntity<ProblemDetail> account(AccountException ex) {
        HttpStatus status = switch (ex.getReason()) {
            case INVALID_INPUT -> HttpStatus.BAD_REQUEST;
            case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
            case EMAIL_ALREADY_USED -> HttpStatus.CONFLICT;
        };
        return ResponseEntity.status(status)
            .body(ProblemDetail.forStatusAndDetail(status, ex.getMessage()));
    }

    /**
     * Validates and applies the requested status transition.
     */
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ProblemDetail> status(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode())
            .body(ProblemDetail.forStatusAndDetail(
                ex.getStatusCode(),
                ex.getReason() == null ? "Ошибка запроса." : ex.getReason()
            ));
    }

    /**
     * Returns a client-readable validation error response.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> validation() {
        return ResponseEntity.badRequest()
            .body(ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Проверьте обязательные поля и длину значений."
            ));
    }

    /**
     * Rejects operations that conflict with the current resource state.
     */
    @ExceptionHandler({DataIntegrityViolationException.class, OptimisticLockingFailureException.class})
    ResponseEntity<ProblemDetail> conflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "Данные конфликтуют с существующей записью."
            ));
    }
}
