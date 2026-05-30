package com.booking.dto.event;

import com.booking.model.enums.SeatTier;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class SeatingTierConfig {

    @NotNull
    private SeatTier tier;

    /**
     * Row labels included in this tier (e.g. ["A", "B", "C"]).
     */
    @NotEmpty
    private List<@NotBlank @Size(max = 8) String> rows;

    @Min(1)
    @Max(100)
    private int seatsPerRow;

    @NotNull
    @DecimalMin(value = "0.0", inclusive = true)
    @Digits(integer = 8, fraction = 2)
    private BigDecimal price;
}
