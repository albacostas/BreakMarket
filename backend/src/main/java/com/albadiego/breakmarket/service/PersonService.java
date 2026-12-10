package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.CreatePersonDto;
import com.albadiego.breakmarket.dto.PersonDto;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.model.Evidence;
import com.albadiego.breakmarket.model.Person;
import com.albadiego.breakmarket.repository.PersonRepository;
import com.albadiego.breakmarket.utils.specifications.EvidenceSpecification;
import com.albadiego.breakmarket.utils.specifications.PeopleSpecification;
import lombok.AllArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

@Service
@AllArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("isAuthenticated()")
public class PersonService {
    private final PersonRepository personRepository;
    private final ObjectMapper mapper;

    // Solo usuarios autenticados
    @PreAuthorize("permitAll()")
    public Page<PersonDto> findAllPeople(String fullName, Pageable page) {
        // Crear el filtro de personas por nombre
        Specification<Person> fullNameFilter = PeopleSpecification.personNameEquals(fullName);

        Specification<Person> specification = Specification.where(fullNameFilter);

        Page<Person> results =  personRepository.findAll(specification, page);

        // Devolver los resultados como DTO
        return results.map(PersonDto::from);
    }

    // Solo usuarios autenticados
    public PersonDto findPersonByUuid(UUID uuid) throws PersonNotFoundException {
        return personRepository
                .findById(uuid)
                .map(PersonDto::from)
                .orElseThrow( () -> new PersonNotFoundException(uuid) );
    }

    // Solo usuarios autenticados
    @Transactional
    public PersonDto insertPerson(CreatePersonDto person) throws PersonAlreadyExistsException {
        // Crear el objeto Person a partir de los parámetros
        Person newPerson = new Person();
        newPerson.setFullName(person.fullName());

        // Comprobar si existe una persona con ese nombre
        boolean exists = personRepository.existsPersonByFullNameEqualsIgnoreCase(person.fullName());

        // Insertar el usuario en la BD y coger el objeto creado
        if(!exists) {
            Person createdPerson = personRepository.save(newPerson);

            // Devolver el nuevo usuario convertido a DTO
            return PersonDto.from(createdPerson);
        }
        else {
            throw new PersonAlreadyExistsException(newPerson);
        }
    }
}
