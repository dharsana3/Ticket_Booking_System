package com.booking.dto.booking;

import com.booking.dto.seat.SeatResponse;
import com.booking.model.enums.BookingStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingResponse {
    private Long id;
    private String bookingReference;
    private Long eventId;
    private String eventTitle;
    private Instant eventStartTime;
    private List<SeatResponse> seats;
    private BookingStatus status;
    private BigDecimal totalAmount;
    private int seatCount;
    private Instant confirmedAt;
    private Instant createdAt;
}
