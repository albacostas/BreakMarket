package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.net.URI;
import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.UNPROCESSABLE_CONTENT, description = "Tipo de apuesta inválido")
public class BetTypeNotSupportedException extends ErrorResponseException {
    public String betType;

    // Constructor
    public BetTypeNotSupportedException(String betType) {
        super(
                HttpStatus.UNPROCESSABLE_CONTENT,
                asProblemDetail(betType),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(String betType) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "El tipo de apuesta " + betType + " no es válido."
        );

        // Establecer sus parámetros
        problem.setTitle("Tipo de apuesta inválido");
        problem.setProperty("acceptedValues", "YES_NO, DATE o PERSON");

        // Devolver el objeto
        return problem;
    }
}
