package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.NOT_FOUND, description = "Persona no encontrada")
public class PersonNotFoundException extends ErrorResponseException {
    // Constructor
    public PersonNotFoundException(UUID personUUID) {
        super(
                HttpStatus.NOT_FOUND,
                asProblemDetail(personUUID),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(UUID personUUID) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                "No se ha encontrado la persona " + personUUID + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Persona no encontrada");

        // Devolver el objeto
        return problem;
    }
}
