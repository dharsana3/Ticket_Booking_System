package com.booking.dto.event;

import com.booking.model.enums.EventCategory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
public class EventRequest {

    @NotBlank
    @Size(max = 200)
    private String title;

    @Size(max = 2000)
    private String description;

    @Size(max = 200)
    private String venue;

    @Size(max = 500)
    private String posterUrl;

    @NotNull
    private EventCategory category;

    @NotNull
    @Future
    private Instant startTime;

    private Instant endTime;

    @NotEmpty
    @Valid
    private List<SeatingTierConfig> seatingTiers;
}
