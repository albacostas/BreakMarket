package com.albadiego.breakmarket.controller;

import com.albadiego.breakmarket.dto.UserDto;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.service.UserService;
import com.albadiego.breakmarket.utils.enums.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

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
                    content = @Content(mediaType = "application/json", array = @ArraySchema(
                            schema = @Schema(implementation = UserDto.class)
                    ))
            )
    })
    @GetMapping
    public ResponseEntity<List<UserDto>> getAllUsers(
            @Parameter(description = "Nombre completo del usuario", example = "Alba Costas", required = false)
            @RequestParam(required = false) String fullName,
            @Parameter(description = "Nombre de usuario", example = "alba_costas", required = false)
            @RequestParam(required = false) String username
    ) {
        return ResponseEntity.ok(userService.findAllUsers(fullName, username));
    }

    @Operation(
            summary = "Obtener un usuario por su ID",
            description = "Buscar un usuario a partir de su identificador único y obtener toda su información"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Usuario encontrado con éxito",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = UserDto.class))
            )
    })
    @GetMapping("/{uuid}")
    public ResponseEntity<UserDto> getUserDetails(
            @Parameter(description = "UUID del usuario", example = "123e4567-e89b-12d3-a456-426614174000", required = true)
            @PathVariable UUID uuid
    ) throws UserNotFoundException {
        return ResponseEntity.ok(userService.findUserByUuid(uuid));
    }
}
