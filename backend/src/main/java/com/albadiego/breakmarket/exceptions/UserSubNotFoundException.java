package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.NOT_FOUND, description = "Subject del usuario no encontrado")
public class UserSubNotFoundException extends ErrorResponseException {
    // Constructor
    public UserSubNotFoundException(String sub) {
        super(
                HttpStatus.NOT_FOUND,
                asProblemDetail(sub),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(String sub) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                "No se ha encontrado el usuario correspondiente con el valor de subject " + sub + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Subject del usuario no encontrado");

        // Devolver el objeto
        return problem;
    }
}
