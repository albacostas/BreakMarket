package com.albadiego.breakmarket.controller;

import com.albadiego.breakmarket.dto.CoupleDto;
import com.albadiego.breakmarket.dto.CreateCoupleDto;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.service.CoupleService;
import com.fasterxml.jackson.annotation.JsonView;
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
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/couples")
@Tag(name = "Parejas", description = "Operaciones para consultar y gestionar las parejas del sistema")
@AllArgsConstructor
public class CoupleController {
    private final CoupleService coupleService;

    @Operation(
            summary = "Obtener una lista de todas las parejas",
            description = "Buscar todas las parejas que contengan los miembros especificados y mostrar su información"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Lista de parejas obtenida con éxito",
                    content = @Content(mediaType = "application/hal+json", array = @ArraySchema(
                            schema = @Schema(implementation = CoupleDto.class)
                    ))
            )
    })
    @GetMapping(produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(CoupleDto.CoupleSummaryView.class)
    public ResponseEntity<PagedModel<EntityModel<CoupleDto>>> getCouples(
            @Parameter(description = "UUID del miembro de la pareja", example = "123e4567-e89b-12d3-a456-426614174000", required = false)
            @RequestParam(required = false) List<UUID> member,
            @Parameter(description = "Nombre del miembro de la pareja", example = "Juan", required = false)
            @RequestParam(required = false) List<String> name,
            @Parameter(description = "Estado de la pareja", example = "BREAK_UP", required = false)
            @RequestParam(required = false) String status,

            // Parámetros para paginación
            @Parameter(description = "Número de página", example = "1", required = false)
            @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = "Tamaño de cada página", example = "10", required = false)
            @RequestParam(required = false, defaultValue = "10") int size,
            @Parameter(description = "Filtro de ordenación", example = "status", required = false)
            @RequestParam(required = false, defaultValue = "") List<String> sort
    ) {
        // Obtener los resultados de la consulta aplicando los filtros necesarios
        Page<CoupleDto> couples = coupleService.findCouples(
                member,
                name,
                status,
                PageRequest.of(
                        page,
                        size,
                        Sort.by(sort.stream().map(key -> key.startsWith("-") ? Sort.Order.desc(key.substring(1)) : Sort.Order.asc(key)).toList())
                )
        );

        // Crear el objeto PagedModel a partir de los resultados
        PagedModel<EntityModel<CoupleDto>> response = PagedModel.of(
                couples.getContent().stream().map(couple -> EntityModel.of(couple,
                        linkTo(methodOn(CoupleController.class).getCoupleDetails(couple.uuid())).withSelfRel()))
                        .toList(),
                new PagedModel.PageMetadata(couples.getSize(), couples.getNumber(), couples.getTotalElements(), couples.getTotalPages())
        );

        // Añadir información de HATEOAS a la respuesta
        response.add(linkTo(methodOn(CoupleController.class).getCouples(member, name, status, page, size, sort)).withSelfRel());
        response.add(linkTo(methodOn(CoupleController.class).getCouples(null, null, null, 0, 10, List.of())).withRel(IanaLinkRelations.COLLECTION));
        response.add(linkTo(methodOn(CoupleController.class).createCouple(null)).withRel("create"));
        if(couples.hasNext()) {
            response.add(linkTo(methodOn(CoupleController.class).getCouples(member, name, status, page + 1, size, sort)).withRel(IanaLinkRelations.NEXT));
        }
        if(couples.hasPrevious()) {
            response.add(linkTo(methodOn(CoupleController.class).getCouples(member, name, status, page - 1, size, sort)).withRel(IanaLinkRelations.PREVIOUS));

        }
        if(couples.getTotalPages() > 0) {
            response.add(linkTo(methodOn(CoupleController.class).getCouples(member, name, status,0, size, sort)).withRel(IanaLinkRelations.FIRST));
            response.add(linkTo(methodOn(CoupleController.class).getCouples(member, name, status,couples.getTotalPages() - 1, size, sort)).withRel(IanaLinkRelations.LAST));
        }

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Obtener la información detallada de una pareja",
            description = "Buscar una pareja por su identificador único y mostar sus detalles"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Pareja encontrada con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = CoupleDto.class))
            )
    })
    @GetMapping(path = "/{uuid}", produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(CoupleDto.CoupleCompleteView.class)
    public ResponseEntity<EntityModel<CoupleDto>> getCoupleDetails(
            @Parameter(description = "UUID de la pareja", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid
    ) throws CoupleNotFoundException {
        // Obtener la pareja del servicio
        CoupleDto couple = coupleService.findCoupleByUuid(uuid);

        // Crear el objeto EntityModel a partir del resultado
        EntityModel<CoupleDto> response = EntityModel.of(couple);

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(CoupleController.class).getCoupleDetails(uuid)).withSelfRel());
        response.add(linkTo(methodOn(CoupleController.class).getCouples(null, null, null, 0, 10, List.of()))
                .withRel(IanaLinkRelations.COLLECTION));
        response.add(linkTo(methodOn(BetController.class).getBets(uuid, null, null, null, null, null, null, null, PageRequest.of(0, 10))).withRel("bets"));

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Crear una nueva pareja",
            description = "Definir los miembros de una nueva pareja y registrarla en el sistema"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Pareja creada con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = CoupleDto.class))
            )
    })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(CoupleDto.CoupleCompleteView.class)
    public ResponseEntity<EntityModel<CoupleDto>> createCouple(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos para la creación de la pareja", required = true)
            @Valid @RequestBody CreateCoupleDto newCouple
    ) throws PersonNotFoundException, CoupleAlreadyExistsException, InvalidCoupleSizeException {
        // Crear la nueva pareja
        CoupleDto couple = coupleService.insertCouple(newCouple);

        // Obtener el objeto EntityModel a partir de la pareja creada
        EntityModel<CoupleDto> response = EntityModel.of(couple);

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(CoupleController.class).getCoupleDetails(couple.uuid())).withSelfRel());
        response.add(linkTo(methodOn(CoupleController.class).getCouples(null, null, null, 0, 10, List.of())).withRel(IanaLinkRelations.COLLECTION));

        return ResponseEntity.created(linkTo(methodOn(CoupleController.class)
                        .getCoupleDetails(couple.uuid())).toUri())
                .body(response);
    }

    @Operation(
            summary = "Modificar el estado de una pareja",
            description = "Cambiar el estado de una pareja identificada por su UUID"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Pareja modificada con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = CoupleDto.class))
            )
    })
    @PatchMapping(path = "/{uuid}", consumes = "application/json-patch+json", produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(CoupleDto.CoupleCompleteView.class)
    public ResponseEntity<EntityModel<CoupleDto>> updateCoupleStatus(
            @Parameter(description = "UUID de la pareja", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Lista de instrucciones JSON Patch", required = true, content = @Content(
                    mediaType = "application/json-patch+json",
                    array = @ArraySchema(
                            schema = @Schema(
                                    type = "object",
                                    example = """
                                        {
                                            "op": "replace",
                                            "path": "/status",
                                            "value": "RELATIONSHIP"
                                        }
                                        """
                            )
                    )))
            @RequestBody List<Map<String, Object>> changes
    ) throws CoupleNotFoundException, UnsupportedPatchPathException, InvalidEnumStateException, InvalidDateException {
        // Aplicar la modificación a la pareja
        CoupleDto couple = coupleService.updateCouple(uuid, changes);

        // Obtener el objeto EntityModel a partir del resultado
        EntityModel<CoupleDto> response = EntityModel.of(couple);

        // Añadir información de HATEOAS
        response.add(linkTo(methodOn(CoupleController.class).getCoupleDetails(uuid)).withSelfRel());
        response.add(linkTo(methodOn(CoupleController.class).getCouples(null, null, null, 0, 10, List.of())).withRel(IanaLinkRelations.COLLECTION));
        return ResponseEntity.ok(response);
    };
}
