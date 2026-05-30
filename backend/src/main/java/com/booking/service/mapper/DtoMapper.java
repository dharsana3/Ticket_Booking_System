package com.booking.service.mapper;

import com.booking.dto.booking.BookingResponse;
import com.booking.dto.event.EventResponse;
import com.booking.dto.seat.SeatResponse;
import com.booking.model.entity.Booking;
import com.booking.model.entity.Event;
import com.booking.model.entity.Seat;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class DtoMapper {

    public EventResponse toEventResponse(Event event) {
        return EventResponse.builder()
                .id(event.getId())
                .title(event.getTitle())
                .description(event.getDescription())
                .venue(event.getVenue())
                .posterUrl(event.getPosterUrl())
                .category(event.getCategory())
                .status(event.getStatus())
                .startTime(event.getStartTime())
                .endTime(event.getEndTime())
                .totalSeats(event.getTotalSeats())
                .availableSeats(event.getAvailableSeats())
                .version(event.getVersion())
                .createdAt(event.getCreatedAt())
                .build();
    }

    public SeatResponse toSeatResponse(Seat seat) {
        return SeatResponse.builder()
                .id(seat.getId())
                .rowLabel(seat.getRowLabel())
                .seatNumber(seat.getSeatNumber())
                .label(seat.getSeatLabel())
                .tier(seat.getTier())
                .price(seat.getPrice())
                .status(seat.getStatus())
                .version(seat.getVersion())
                .build();
    }

    public List<SeatResponse> toSeatResponses(List<Seat> seats) {
        return seats.stream()
                .sorted(Comparator.comparing(Seat::getRowLabel).thenComparing(Seat::getSeatNumber))
                .map(this::toSeatResponse)
                .collect(Collectors.toList());
    }

    public BookingResponse toBookingResponse(Booking booking) {
        return BookingResponse.builder()
                .id(booking.getId())
                .bookingReference(booking.getBookingReference())
                .eventId(booking.getEvent().getId())
                .eventTitle(booking.getEvent().getTitle())
                .eventStartTime(booking.getEvent().getStartTime())
                .seats(toSeatResponses(booking.getSeats().stream().toList()))
                .status(booking.getStatus())
                .totalAmount(booking.getTotalAmount())
                .seatCount(booking.getSeatCount())
                .confirmedAt(booking.getConfirmedAt())
                .createdAt(booking.getCreatedAt())
                .build();
    }
}
