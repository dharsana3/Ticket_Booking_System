package com.booking.dto.event;

import com.booking.model.enums.EventCategory;
import com.booking.model.enums.EventStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventResponse {
    private Long id;
    private String title;
    private String description;
    private String venue;
    private String posterUrl;
    private EventCategory category;
    private EventStatus status;
    private Instant startTime;
    private Instant endTime;
    private int totalSeats;
    private int availableSeats;
    private Long version;
    private Instant createdAt;
}
