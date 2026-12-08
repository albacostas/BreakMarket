package com.albadiego.breakmarket.controller;

import com.albadiego.breakmarket.dto.UserDto;
import com.albadiego.breakmarket.security.Auth0Claims;
import com.albadiego.breakmarket.service.UserService;
import com.fasterxml.jackson.annotation.JsonView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import lombok.AllArgsConstructor;
import org.springframework.hateoas.MediaTypes;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@AllArgsConstructor
public class AuthController {
    private final UserService userService;

    @Operation(
            summary = "Obtener los datos de tu usuario",
            description = "Obtiene toda la información del usuario y actualiza su información"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Usuario encontrado con éxito",
                    content = @Content(mediaType = "application/hal+json", schema = @Schema(implementation = UserDto.class))
            )
    })
    @GetMapping(path = "/me", produces = MediaTypes.HAL_JSON_VALUE)
    @JsonView(UserDto.UserPrivateView.class)
    public UserDto me(@AuthenticationPrincipal Jwt principal) {
        Auth0Claims.requireSubject(principal);
        return userService.syncOAuthUser(
                principal.getSubject(),
                Auth0Claims.requireVerifiedEmail(principal),
                principal.getClaimAsString("https://breakmarket-api/name"),
                principal.getClaimAsString("https://breakmarket-api/nickname"),
                Auth0Claims.requireRole(principal)
        );
    }
}
