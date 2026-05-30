package com.booking.service;

import com.booking.dto.event.EventRequest;
import com.booking.dto.event.EventResponse;
import com.booking.dto.event.SeatingTierConfig;
import com.booking.exception.ResourceNotFoundException;
import com.booking.model.entity.Event;
import com.booking.model.entity.Seat;
import com.booking.model.enums.EventCategory;
import com.booking.model.enums.EventStatus;
import com.booking.model.enums.SeatStatus;
import com.booking.repository.EventRepository;
import com.booking.repository.SeatRepository;
import com.booking.service.mapper.DtoMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class EventService {

    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;
    private final DtoMapper mapper;

    @Transactional
    public EventResponse createEvent(EventRequest req) {
        Event event = Event.builder()
                .title(req.getTitle())
                .description(req.getDescription())
                .venue(req.getVenue())
                .posterUrl(req.getPosterUrl())
                .category(req.getCategory())
                .startTime(req.getStartTime())
                .endTime(req.getEndTime())
                .status(EventStatus.ON_SALE)
                .totalSeats(0)
                .availableSeats(0)
                .build();

        List<Seat> seats = generateSeats(event, req.getSeatingTiers());
        event.setSeats(seats);
        event.setTotalSeats(seats.size());
        event.setAvailableSeats(seats.size());

        Event saved = eventRepository.save(event);
        log.info("Created event id={} title='{}' totalSeats={}", saved.getId(), saved.getTitle(), saved.getTotalSeats());
        return mapper.toEventResponse(saved);
    }

    @Transactional
    public EventResponse updateEvent(Long id, EventRequest req) {
        Event event = eventRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Event", id));
        event.setTitle(req.getTitle());
        event.setDescription(req.getDescription());
        event.setVenue(req.getVenue());
        event.setPosterUrl(req.getPosterUrl());
        event.setCategory(req.getCategory());
        event.setStartTime(req.getStartTime());
        event.setEndTime(req.getEndTime());
        return mapper.toEventResponse(event);
    }

    @Transactional
    public void cancelEvent(Long id) {
        Event event = eventRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Event", id));
        event.setStatus(EventStatus.CANCELLED);
        log.info("Cancelled event id={}", id);
    }

    @Transactional
    public void deleteEvent(Long id) {
        if (!eventRepository.existsById(id)) {
            throw new ResourceNotFoundException("Event", id);
        }
        eventRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public EventResponse getEvent(Long id) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Event", id));
        // Sync available seats from authoritative count
        long available = seatRepository.countAvailableByEventId(id);
        event.setAvailableSeats((int) available);
        return mapper.toEventResponse(event);
    }

    @Transactional(readOnly = true)
    public Page<EventResponse> listEvents(EventCategory category, EventStatus status, Pageable pageable) {
        Page<Event> page;
        if (category != null && status != null) {
            page = eventRepository.findByCategoryAndStatus(category, status, pageable);
        } else if (status != null) {
            page = eventRepository.findByStatus(status, pageable);
        } else {
            page = eventRepository.findAll(pageable);
        }
        return page.map(mapper::toEventResponse);
    }

    @Transactional(readOnly = true)
    public Page<EventResponse> listUpcoming(Pageable pageable) {
        Page<Event> page = eventRepository.findUpcomingEvents(
                Instant.now(),
                List.of(EventStatus.ON_SALE, EventStatus.SCHEDULED),
                pageable
        );
        return page.map(mapper::toEventResponse);
    }

    private List<Seat> generateSeats(Event event, List<SeatingTierConfig> tiers) {
        List<Seat> seats = new ArrayList<>();
        for (SeatingTierConfig tier : tiers) {
            for (String row : tier.getRows()) {
                for (int n = 1; n <= tier.getSeatsPerRow(); n++) {
                    seats.add(Seat.builder()
                            .event(event)
                            .rowLabel(row.toUpperCase())
                            .seatNumber(n)
                            .tier(tier.getTier())
                            .price(tier.getPrice())
                            .status(SeatStatus.AVAILABLE)
                            .build());
                }
            }
        }
        return seats;
    }
}
