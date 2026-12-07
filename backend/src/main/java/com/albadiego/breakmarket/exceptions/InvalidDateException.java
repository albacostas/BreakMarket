package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;
import java.util.List;

@ApiErrorStatus(value = HttpStatus.UNPROCESSABLE_CONTENT, description = "Formato de fecha inválido")
public class InvalidDateException extends ErrorResponseException {
    // Constructor
    public InvalidDateException(List<List<String>> invalidDates) {
        super(
                HttpStatus.UNPROCESSABLE_CONTENT,
                asProblemDetail(invalidDates),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(List<List<String>> invalidDates) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "Las fechas especificadas no tiene un formato válido: " + invalidDates + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Formato de fecha inválido");
        problem.setProperty("validFormat", "YYYY-mm-dd");

        // Devolver el objeto
        return problem;
    }
}
