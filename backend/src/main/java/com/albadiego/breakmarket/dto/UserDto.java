package com.albadiego.breakmarket.dto;

import com.albadiego.breakmarket.model.User;
import com.albadiego.breakmarket.utils.enums.UserRole;
import com.fasterxml.jackson.annotation.JsonView;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record UserDto (
        @JsonView(UserSummaryView.class)
        @Schema(description = "Identificador único del usuario", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID uuid,
        @JsonView(UserSummaryView.class)
        @Schema(description = "Nombre de usuario", example = "alba05")
        String username,
        @JsonView(UserDetailedView.class)
        @Schema(description = "Nombre completo del usuario", example = "Alba Costas")
        String fullName,
        @JsonView(UserDetailedView.class)
        @Schema(description = "Dirección de correo electrónico del usuario", example = "alba@gmail.com")
        String email,
        @JsonView(UserPrivateView.class)
        @Schema(description = "Cantidad de monedas en la cuenta del usuario", example = "1000")
        BigDecimal coins,
        @JsonView(UserDetailedView.class)
        @Schema(description = "Rol del usuario", example = "ADMIN")
        UserRole role
) {
        public interface UserSummaryView {}
        public interface UserDetailedView extends UserSummaryView {}
        public interface UserPrivateView extends UserDetailedView {}

        // Método auxiliar para convertir los objetos del modelo a DTO
        public static UserDto from(User user) {
                return new UserDto(
                        user.getUuid(),
                        user.getUsername(),
                        user.getFullName(),
                        user.getEmail(),
                        user.getCoins(),
                        user.getRole()
                );
        }
}
