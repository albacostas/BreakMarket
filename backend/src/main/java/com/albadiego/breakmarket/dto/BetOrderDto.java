package com.albadiego.breakmarket.dto;

import com.albadiego.breakmarket.model.BetOrder;
import com.albadiego.breakmarket.utils.enums.BetOrderStatus;
import com.albadiego.breakmarket.utils.enums.BetOrderType;
import com.fasterxml.jackson.annotation.JsonView;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record BetOrderDto(
        @JsonView(BetOrderSummaryView.class)
        @Schema(description = "Identificador único del pedido", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID orderUUID,
        @JsonView(BetOrderSummaryView.class)
        @Schema(description = "Identificador único del usuario que realizó el pedido", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID userUUID,
        @JsonView(BetOrderSummaryView.class)
        @Schema(description = "Identificador único de la apuesta sobre la que se hace el pedido", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID betUUID,
        @JsonView(BetOrderSummaryView.class)
        @Schema(description = "Identificador único de la opción dentro de la apuesta", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID optionUUID,
        // TODO - Comprobar documentación de las fechas
        @JsonView(BetOrderSummaryView.class)
        Instant createdDate,
        @JsonView(BetOrderSummaryView.class)
        @Schema(description = "Tipo del pedido", example = "BUY", accessMode = Schema.AccessMode.READ_ONLY)
        BetOrderType orderType,
        @JsonView(BetOrderSummaryView.class)
        @Schema(description = "Tasa límite para la ejecución del pedido", example = "1.13", accessMode = Schema.AccessMode.READ_ONLY)
        BigDecimal targetRate,
        @JsonView(BetOrderSummaryView.class)
        @Schema(description = "Cantidad de posiciones sobre las que se desea comprar/vender", example = "5", accessMode = Schema.AccessMode.READ_ONLY)
        Integer quantity,
        @JsonView(BetOrderSummaryView.class)
        @Schema(description = "Estado del pedido", example = "PENDING", accessMode = Schema.AccessMode.READ_ONLY)
        BetOrderStatus status,
        @JsonView(BetOrderCompletedView.class)
        @Schema(description = "Ticket resultado de la ejecución del pedido", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID ticket,
        @JsonView(BetOrderFailedView.class)
        @Schema(description = "Causa del error del pedido", example = "El usuario no tiene monedas suficientes para ejecutar el pedido", accessMode = Schema.AccessMode.READ_ONLY)
        String errorMessage
) {
        // Crear vistas diferentes dependiendo del estado
        public interface BetOrderSummaryView{}
        public interface BetOrderCompletedView extends BetOrderSummaryView{}
        public interface BetOrderFailedView extends BetOrderSummaryView{}
        public interface BetOrderCompleteView extends BetOrderCompletedView, BetOrderFailedView{}

        // Método auxiliar para convertir un objeto del modelo a DTO
        public static BetOrderDto from(BetOrder order) {
                return new BetOrderDto(
                        order.getUuid(),
                        order.getUser().getUuid(),
                        order.getBet().getUuid(),
                        order.getOption().getUuid(),
                        order.getCreatedDate(),
                        order.getOrderType(),
                        order.getTargetRate(),
                        order.getQuantity(),
                        order.getStatus(),
                        order.getBetTicket() == null ? null : order.getBetTicket().getUuid(),
                        order.getErrorMessage()
                );
        }
}
