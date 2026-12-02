package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;
import java.util.List;

@ApiErrorStatus(value = HttpStatus.UNPROCESSABLE_CONTENT, description = "Valores de estado inválidos")
public class InvalidEnumStateException extends ErrorResponseException {
    // Constructor
    public InvalidEnumStateException(List<List<String>> invalidStates, List<String> validStates) {
        super(
                HttpStatus.UNPROCESSABLE_CONTENT,
                asProblemDetail(invalidStates, validStates),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(List<List<String>> invalidStates, List<String> validStates) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "Los valores de estado especificados no son válidos: " + invalidStates + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Valores de estados inválidos");
        problem.setProperty("validStates", validStates);

        // Devolver el objeto
        return problem;
    }
}
