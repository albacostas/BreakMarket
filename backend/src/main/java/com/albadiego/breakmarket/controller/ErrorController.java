package com.albadiego.breakmarket.controller;

import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.utils.exceptions.JsonPatchFailedException;
import org.springframework.core.convert.ConversionFailedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestControllerAdvice
public class ErrorController extends ResponseEntityExceptionHandler {
    /**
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
