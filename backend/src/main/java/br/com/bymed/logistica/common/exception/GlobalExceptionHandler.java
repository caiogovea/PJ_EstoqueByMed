package br.com.bymed.logistica.common.exception;

import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * Centraliza o tratamento de `GlobalExceptionHandler` na aplicação.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Object> handleBadRequest(IllegalArgumentException exception) {
        String msg = exception.getMessage() != null ? exception.getMessage() : "Requisição inválida.";
        return ResponseEntity.badRequest().body(Map.of("success", false, "error", msg));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Object> handleConflictState(IllegalStateException exception) {
        String msg = exception.getMessage() != null ? exception.getMessage() : "Conflito de estado na operação.";
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("success", false, "error", msg));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Object> handleResponseStatus(ResponseStatusException exception) {
        String msg = exception.getReason() != null ? exception.getReason() : "Erro ao processar a solicitação.";
        return ResponseEntity.status(exception.getStatusCode()).body(Map.of("success", false, "error", msg));
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<Object> handleNotFound(EntityNotFoundException exception) {
        String msg = exception.getMessage() != null ? exception.getMessage() : "Registro não encontrado.";
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("success", false, "error", msg));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Object> handleForbidden(AccessDeniedException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
            Map.of("success", false, "error", "Você não possui permissão para esta operação.")
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Object> handleValidation(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult()
            .getFieldErrors()
            .stream()
            .findFirst()
            .map(FieldError::getDefaultMessage)
            .orElse("Dados inválidos.");
        return ResponseEntity.badRequest().body(Map.of("success", false, "error", message));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Object> handleConstraint(ConstraintViolationException exception) {
        return ResponseEntity.badRequest().body(
            Map.of("success", false, "error", "Os dados informados são inválidos.")
        );
    }
}
