package com.albadiego.breakmarket.dto;

import com.albadiego.breakmarket.utils.enums.CoupleState;
import com.fasterxml.jackson.annotation.JsonView;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CoupleDto (
        @JsonView(CoupleSummaryView.class)
        @NotNull
        @Schema(description = "Identificador único de la pareja", example = "123e4567-e89b-12d3-a456-426614174000", accessMode = Schema.AccessMode.READ_ONLY)
        UUID uuid,
        @JsonView(CoupleSummaryView.class)
        @NotNull
        @Schema(description = "Estado de la pareja", example = "AFFAIR")
        CoupleState status,
        @JsonView(CoupleCompleteView.class)
        @NotNull
        Instant startDate,
        @JsonView(CoupleCompleteView.class)
        Instant endDate,
        @JsonView(CoupleSummaryView.class)
        @NotNull
        @NotEmpty
        @ArraySchema(schema = @Schema(implementation = PersonDto.class))
        List<PersonDto> members
){
        public interface CoupleSummaryView {}
        public interface CoupleCompleteView extends CoupleSummaryView {}
}
