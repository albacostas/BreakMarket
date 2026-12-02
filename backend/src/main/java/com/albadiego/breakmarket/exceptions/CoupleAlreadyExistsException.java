package com.albadiego.breakmarket.exceptions;

import com.albadiego.breakmarket.model.Person;
import com.albadiego.breakmarket.utils.annotations.ApiErrorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

@ApiErrorStatus(value = HttpStatus.CONFLICT, description = "Pareja ya existente entre las personas especificadas")
public class CoupleAlreadyExistsException extends ErrorResponseException {
    // Constructor
    public CoupleAlreadyExistsException(Person personA, Person personB) {
        super(
                HttpStatus.CONFLICT,
                asProblemDetail(personA, personB),
                null
        );
    }

    // Crear el ProblemDetail para esta excepción
    private static ProblemDetail asProblemDetail(Person personA, Person personB) {
        // Crear el objeto ProblemDetail
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "Ya existe una pareja entre " + personA.getFullName() + " y " + personB.getFullName() + "."
        );

        // Establecer sus parámetros
        problem.setTitle("Pareja ya existe");
        problem.setProperty("personA", personA.getUuid());
        problem.setProperty("personB", personB.getUuid());

        // Devolver el objeto
        return problem;
    }
}
