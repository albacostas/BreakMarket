package com.albadiego.breakmarket.controller;

import org.jspecify.annotations.NonNull;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.databind.exc.InvalidFormatException;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.stream.Collectors;

@RestControllerAdvice
public class ErrorController extends ResponseEntityExceptionHandler {
    // Captura los errores de argumentos inválidos enviados a los servicios
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleIllegalArgumentException(IllegalArgumentException exception) {
        return new ResponseEntity<>(exception.getMessage(), HttpStatus.BAD_REQUEST);
    }

    // Captura los errores de operaciones no permitidas por el estado del recurso
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<String> handleIllegalStateException(IllegalStateException exception) {
        return new ResponseEntity<>(exception.getMessage(), HttpStatus.CONFLICT);
    }

    // Captura los errores de serialización en los enums
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            @NonNull HttpMessageNotReadableException ex,
            @NonNull HttpHeaders headers,
            @NonNull HttpStatusCode status,
            @NonNull WebRequest request)
    {
        InvalidFormatException invalidFormat =
                findCause(ex, InvalidFormatException.class);

        if (invalidFormat != null) {

            Class<?> targetType = invalidFormat.getTargetType();

            if (targetType.isEnum()) {
                return createProblem(
                        "El valor '%s' no es válido. Valores permitidos: %s"
                                .formatted(
                                        invalidFormat.getValue(),
                                        Arrays.stream(targetType.getEnumConstants())
                                                .map(Object::toString)
                                                .collect(Collectors.joining(", "))
                                ),
                        ex, headers, request
                );
            }

            if (targetType == LocalDate.class) {
                return createProblem(
                        "La fecha '%s' no tiene un formato válido. Utiliza yyyy-MM-dd."
                                .formatted(invalidFormat.getValue()),
                        ex, headers, request
                );
            }
        }

        return super.handleHttpMessageNotReadable(ex, headers, status, request);
    }

    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            @NonNull HttpHeaders headers,
            @NonNull HttpStatusCode status,
            @NonNull WebRequest request) {

        String errors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining(", "));

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                errors
        );

        problem.setTitle("Error de validación");

        return handleExceptionInternal(
                ex,
                problem,
                headers,
                HttpStatus.BAD_REQUEST,
                request
        );
    }

    private <T extends Throwable> T findCause(Throwable throwable, Class<T> type) {
        Throwable current = throwable;

        while (current != null) {
            if (type.isInstance(current)) {
                return type.cast(current);
            }

            current = current.getCause();
        }

        return null;
    }

    private ResponseEntity<Object> createProblem(
            String detail,
            Exception ex,
            HttpHeaders headers,
            WebRequest request) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                detail
        );

        problem.setTitle("Error de validación");

        return handleExceptionInternal(
                ex,
                problem,
                headers,
                HttpStatus.BAD_REQUEST,
                request
        );
    }

    /*
    // Captura los errores al aplicar un JSON Patch
    @ExceptionHandler(JsonPatchFailedException.class)
    public ResponseEntity<String> handleJsonPatchFailedException(JsonPatchFailedException exception) {
        return new ResponseEntity<>(exception.getMessage(), HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(GeneralConstraintViolationException.class)
    public ResponseEntity<String> handleGeneralConstraintViolationException(GeneralConstraintViolationException exception) {
        return new ResponseEntity<>("Conflicto de integridad en la base de datos: " + exception.getMessage(), HttpStatus.CONFLICT);
    }

    // Manejar los errores de Validación de Hibernate

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidationException(
            MethodArgumentNotValidException ex
    ) {
        Map<String, String> errors = new HashMap<>();

        ex.getBindingResult().getFieldErrors().forEach(error ->
                errors.put(error.getField(), error.getDefaultMessage())
        );

        return ResponseEntity.badRequest().body(errors);
    }
    **/
}
