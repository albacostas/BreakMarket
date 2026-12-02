package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

@ApiErrorStatus(value = HttpStatus.CONFLICT, description = "Correo electrónico en uso por otro usuario")
public class EmailAlreadyUsedException extends ErrorResponseException {
    // Constructor
    public EmailAlreadyUsedException(String email) {
        super(
                HttpStatus.CONFLICT,
                asProblemDetail(email),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(String email) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "Ya existe un usuario registrado con el correo electrónico " + email + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Correo electrónico ya usado");

        // Devolver el objeto
        return problem;
    }
}
