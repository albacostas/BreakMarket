package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.model.Person;
import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

@ApiErrorStatus(value = HttpStatus.CONFLICT, description = "Persona ya existente")
public class PersonAlreadyExistsException extends ErrorResponseException {
    // Constructor
    public PersonAlreadyExistsException(Person person) {
        super(
                HttpStatus.CONFLICT,
                asProblemDetail(person),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(Person person) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "Ya existe una persona llamada " + person.getFullName() + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Persona ya existente");

        // Devolver el objeto
        return problem;
    }
}
