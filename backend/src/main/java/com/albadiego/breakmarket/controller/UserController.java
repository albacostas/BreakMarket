package com.albadiego.breakmarket.controller;

import com.albadiego.breakmarket.dto.EvidenceDto;
import com.albadiego.breakmarket.dto.UserDto;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.service.UserService;
import com.albadiego.breakmarket.utils.enums.UserRole;
import com.fasterxml.jackson.annotation.JsonView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Usuarios", description = "Operaciones para consultar y gestionar los usuarios del sistema")
@AllArgsConstructor
public class UserController {
    private final UserService userService;

    @Operation(
            summary = "Obtener una lista de todos los usuarios",
            description = "Buscar todos los usuarios que cumplan con los filtros establecidos y mostrar su información"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Lista de usuarios obtenida con éxito",
                    content = @Content(mediaType = "application/hal+json", array = @ArraySchema(
                            schema = @Schema(implementation = UserDto.class)
                    ))
            )
    })
    @GetMapping(produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(UserDto.UserSummaryView.class)
    public ResponseEntity<PagedModel<UserDto>> getAllUsers(
            @Parameter(description = "Nombre de usuario", example = "alba_costas", required = false)
            @RequestParam(required = false) String username,

            // Parámetros para paginación
            @Parameter(description = "Número de página", example = "1", required = false)
            @RequestParam(required = false, defaultValue = "0") int page,
            @Parameter(description = "Tamaño de cada página", example = "10", required = false)
            @RequestParam(required = false, defaultValue = "10") int size,
            @Parameter(description = "Filtro de ordenación", example = "startDate", required = false)
            @RequestParam(required = false, defaultValue = "") List<String> sort
    ) {
        // Buscar la lista de usuarios aplicando los filtros establecidos
        Page<UserDto> users = userService.findAllUsers(
                username,
                PageRequest.of(
                        page,
                        size,
                        Sort.by(sort.stream().map(key -> key.startsWith("-") ? Sort.Order.desc(key.substring(1)) : Sort.Order.asc(key)).toList())
                )
        );

        // Crear el objeto PagedModel a partir de los resultados
        PagedModel<UserDto> response = PagedModel.of(
                users.getContent(),
                new PagedModel.PageMetadata(users.getSize(), users.getNumber(), users.getTotalElements(), users.getTotalPages())

        );

        // Añadir información de HATEOAS
        if(users.hasNext()) {
            response.add(linkTo(methodOn(UserController.class).getAllUsers(username,page + 1, size, sort)).withRel(IanaLinkRelations.NEXT));
        }
        if(users.hasPrevious()) {
            response.add(linkTo(methodOn(UserController.class).getAllUsers(username, page - 1, size, sort)).withRel(IanaLinkRelations.PREVIOUS));

        }
        if(users.getTotalPages() > 0) {
            response.add(linkTo(methodOn(UserController.class).getAllUsers(username, 0, size, sort)).withRel(IanaLinkRelations.FIRST));
            response.add(linkTo(methodOn(UserController.class).getAllUsers(username, users.getTotalPages() - 1, size, sort)).withRel(IanaLinkRelations.LAST));

        }

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Obtener un usuario por su ID",
            description = "Buscar un usuario a partir de su identificador único y obtener toda su información"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Usuario encontrado con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = UserDto.class))
            )
    })
    @GetMapping(path = "/{uuid}", produces = MediaTypes.HAL_JSON_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    @JsonView(UserDto.UserDetailedView.class)
    public ResponseEntity<EntityModel<UserDto>> getUserDetails(
            @Parameter(description = "UUID del usuario", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid
    ) throws UserNotFoundException {
        // Buscar el usuario solicitado
        UserDto user = userService.findUserByUuid(uuid);

        // Obtener el objeto EntityModel a partir del resultado anterior
        EntityModel<UserDto> response = EntityModel.of(user);

        // Añadir información de HATEOAS

        return ResponseEntity.ok(response);
    }
}
