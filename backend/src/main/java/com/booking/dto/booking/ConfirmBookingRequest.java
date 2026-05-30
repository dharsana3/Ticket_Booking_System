package com.booking.dto.booking;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ConfirmBookingRequest {

    @NotBlank
    private String holdToken;

    @NotBlank
    private String paymentMethod;
}
