package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.List;

@ApiErrorStatus(value = HttpStatus.UNPROCESSABLE_CONTENT, description = "Valores de estado de la prueba inválidos")
public class InvalidEvidenceStateException extends ErrorResponseException {
    // Constructor
    public InvalidEvidenceStateException(String state, List<String> validStates) {
        super(
                HttpStatus.UNPROCESSABLE_CONTENT,
                asProblemDetail(state, validStates),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(String state, List<String> validStates) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "El valor de estado " + state + " no es válido para una prueba."
        );

        // Establecer sus parámetros
        problem.setTitle("Valor de estado de la prueba inválido");
        problem.setProperty("validStates", validStates);

        // Devolver el objeto
        return problem;
    }
}
