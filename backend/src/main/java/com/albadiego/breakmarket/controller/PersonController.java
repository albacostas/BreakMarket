package com.albadiego.breakmarket.controller;

import com.albadiego.breakmarket.dto.CreatePersonDto;
import com.albadiego.breakmarket.dto.PersonDto;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.service.PersonService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.PagedModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/people")
@Tag(name = "Personas", description = "Operaciones para consultar y gestionar las personas que forman las parejas del sistema")
@AllArgsConstructor
public class PersonController {
    private final PersonService personService;

    @Operation(
            summary = "Obtener una lista de todas las personas",
            description = "Buscar todas las personas que cumplan con los filtros establecidos y mostrar su información"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Lista de personas obtenida con éxito",
                    content = @Content(mediaType = "application/hal+json", array = @ArraySchema(
                            schema = @Schema(implementation = PersonDto.class)
                    ))
            )
    })
    @GetMapping(produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<PagedModel<EntityModel<PersonDto>>> getAllPeople(
            @Parameter(description = "Nombre de la persona", example = "Alba", required = false)
            @RequestParam(required = false) String fullName,

            // Parámetros para paginación
            @Parameter(description = "Número de página", example = "1", required = false)
            @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = "Tamaño de cada página", example = "10", required = false)
            @RequestParam(required = false, defaultValue = "10") int size,
            @Parameter(description = "Filtro de ordenación", example = "startDate", required = false)
            @RequestParam(required = false, defaultValue = "") List<String> sort
    ) {
        // Realizar la consulta al servicio con los filtros
        Page<PersonDto> people = personService.findAllPeople(
                fullName,
                PageRequest.of(
                        page,
                        size,
                        Sort.by(sort.stream().map(key -> key.startsWith("-") ? Sort.Order.desc(key.substring(1)) : Sort.Order.asc(key)).toList())
                )
        );

        // Obtener el objeto PagedModel a partir del resultado
        PagedModel<EntityModel<PersonDto>> response = PagedModel.of(
                people.getContent().stream().map(person -> EntityModel.of(person,
                        linkTo(methodOn(PersonController.class).getPersonDetails(person.uuid())).withSelfRel()))
                        .toList(),
                new PagedModel.PageMetadata(people.getSize(), people.getNumber(), people.getTotalElements(), people.getTotalPages())
        );

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(PersonController.class).getAllPeople(fullName, page, size, sort)).withSelfRel());
        response.add(linkTo(methodOn(PersonController.class).getAllPeople(null, 0, 10, List.of())).withRel(IanaLinkRelations.COLLECTION));
        response.add(linkTo(methodOn(PersonController.class).createPerson(null)).withRel("create"));
        if(people.hasNext()) {
            response.add(linkTo(methodOn(PersonController.class).getAllPeople(fullName, page + 1, size, sort)).withRel(IanaLinkRelations.NEXT));
        }
        if(people.hasPrevious()) {
            response.add(linkTo(methodOn(PersonController.class).getAllPeople(fullName, page - 1, size, sort)).withRel(IanaLinkRelations.PREVIOUS));

        }
        if(people.getTotalPages() > 0) {
            response.add(linkTo(methodOn(PersonController.class).getAllPeople(fullName, 0, size, sort)).withRel(IanaLinkRelations.FIRST));
            response.add(linkTo(methodOn(PersonController.class).getAllPeople(fullName, people.getTotalPages() - 1, size, sort)).withRel(IanaLinkRelations.LAST));
        }

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Obtener una persona por su ID",
            description = "Buscar una persona a partir de su identificador único y obtener toda su información"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Persona encontrada con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = PersonDto.class))
            )
    })
    @GetMapping(path = "/{uuid}", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<PersonDto>> getPersonDetails(
            @Parameter(description = "UUID de la persona", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid
    ) throws PersonNotFoundException {
        // Buscar la persona seleccionada
        PersonDto person = personService.findPersonByUuid(uuid);

        // Obtener el objeto EntityModel a partir del resultado
        EntityModel<PersonDto> response = EntityModel.of(person);

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(PersonController.class).getPersonDetails(uuid)).withSelfRel());
        response.add(linkTo(methodOn(PersonController.class).getAllPeople(null, 0, 10, List.of())).withRel(IanaLinkRelations.COLLECTION));
        response.add(linkTo(methodOn(CoupleController.class).getCouples(List.of(uuid), null, null, 0, 10, List.of())).withRel("couples"));

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Crear una nueva persona",
            description = "Definir las características de una nueva persona y añadirla al sistema"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Persona creada con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = PersonDto.class))
            )
    })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<PersonDto>> createPerson(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos para la creación de la persona", required = true)
            @Valid @RequestBody CreatePersonDto newUser
    ) throws PersonAlreadyExistsException {
        // Crear la nueva persona
        PersonDto person = personService.insertPerson(newUser);

        // Obtener el objeto EntityModel a partir de la persona creada
        EntityModel<PersonDto> response = EntityModel.of(person);

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(PersonController.class).getPersonDetails(person.uuid())).withSelfRel());
        response.add(linkTo(methodOn(PersonController.class).getAllPeople(null, 0, 10, List.of())).withRel(IanaLinkRelations.COLLECTION));
        return ResponseEntity.created(linkTo(methodOn(PersonController.class).getPersonDetails(person.uuid())).toUri()).body(response);
    }
}
