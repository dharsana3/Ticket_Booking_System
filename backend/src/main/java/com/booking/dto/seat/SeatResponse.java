package com.booking.dto.seat;

import com.booking.model.enums.SeatStatus;
import com.booking.model.enums.SeatTier;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeatResponse {
    private Long id;
    private String rowLabel;
    private int seatNumber;
    private String label;
    private SeatTier tier;
    private BigDecimal price;
    private SeatStatus status;
    private Long version;
}
