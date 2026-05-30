package com.booking.service;

import com.booking.dto.seat.SeatMapResponse;
import com.booking.dto.seat.SeatResponse;
import com.booking.exception.ResourceNotFoundException;
import com.booking.model.entity.Event;
import com.booking.model.entity.Seat;
import com.booking.model.enums.SeatStatus;
import com.booking.repository.EventRepository;
import com.booking.repository.SeatRepository;
import com.booking.service.mapper.DtoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SeatService {

    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;
    private final DtoMapper mapper;

    /**
     * Read-only seat map for the frontend. This is what gets polled or
     * pushed via WebSocket on each seat change. Uses no DB locks.
     */
    @Transactional(readOnly = true)
    public SeatMapResponse getSeatMap(Long eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event", eventId));

        List<Seat> seats = seatRepository.findByEventIdOrderByRowLabelAscSeatNumberAsc(eventId);

        Map<SeatStatus, Integer> counts = new EnumMap<>(SeatStatus.class);
        for (Seat s : seats) {
            counts.merge(s.getStatus(), 1, Integer::sum);
        }

        List<SeatResponse> seatResponses = seats.stream().map(mapper::toSeatResponse).toList();

        return SeatMapResponse.builder()
                .eventId(event.getId())
                .eventTitle(event.getTitle())
                .totalSeats(seats.size())
                .availableSeats(counts.getOrDefault(SeatStatus.AVAILABLE, 0))
                .heldSeats(counts.getOrDefault(SeatStatus.HELD, 0))
                .bookedSeats(counts.getOrDefault(SeatStatus.BOOKED, 0))
                .seats(seatResponses)
                .generatedAt(Instant.now())
                .build();
    }
}
