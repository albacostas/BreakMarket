package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.List;

@ApiErrorStatus(value = HttpStatus.UNPROCESSABLE_CONTENT, description = "Confirmación de imagen inválida")
public class InvalidImageConfirmationException extends ErrorResponseException {
    // Constructor
    public InvalidImageConfirmationException(String message) {
        super(
                HttpStatus.UNPROCESSABLE_CONTENT,
                asProblemDetail(message),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(String mensaje) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "No se ha podido procesar la subida de la imagen."
        );

        // Establecer sus parámetros
        problem.setTitle("Confirmación de imagen inválida");
        problem.setProperty("message", mensaje);

        // Devolver el objeto
        return problem;
    }
}
