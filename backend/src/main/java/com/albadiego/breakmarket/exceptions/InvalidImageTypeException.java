package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.List;

@ApiErrorStatus(value = HttpStatus.UNPROCESSABLE_CONTENT, description = "Formato de imagen inválido")
public class InvalidImageTypeException extends ErrorResponseException {
    // Constructor
    public InvalidImageTypeException(String format) {
        super(
                HttpStatus.UNPROCESSABLE_CONTENT,
                asProblemDetail(format),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(String format) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "El formato de imagen " + format + " no es válido."
        );

        // Establecer sus parámetros
        problem.setTitle("Formato de imagen inválido");
        problem.setProperty("validStates", List.of("image/jpeg", "image/png", "image/webp"));

        // Devolver el objeto
        return problem;
    }
}
