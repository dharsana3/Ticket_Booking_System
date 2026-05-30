package com.booking.dto.booking;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class HoldRequest {

    @NotNull
    private Long eventId;

    @NotEmpty
    @Size(min = 1, max = 10, message = "You can hold between 1 and 10 seats per request")
    private List<Long> seatIds;
}
