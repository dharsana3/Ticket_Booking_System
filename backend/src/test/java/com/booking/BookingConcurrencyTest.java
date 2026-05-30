package com.booking;

import com.booking.dto.booking.HoldRequest;
import com.booking.dto.booking.HoldResponse;
import com.booking.exception.BusinessException;
import com.booking.model.entity.Event;
import com.booking.model.entity.Seat;
import com.booking.model.entity.User;
import com.booking.model.enums.*;
import com.booking.repository.*;
import com.booking.service.BookingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that multiple parallel attempts to book the same seats result in
 * exactly one success and N-1 failures — never double-booking.
 *
 * This test exercises the real concurrency stack: the in-JVM ReentrantLock,
 * PESSIMISTIC_WRITE row locks, and the conditional UPDATE guard.
 *
 * Run with:
 *   mvn test -Dtest=BookingConcurrencyTest -Dspring.profiles.active=h2
 */
@SpringBootTest
@ActiveProfiles("h2")
@DirtiesContext
class BookingConcurrencyTest {

    @Autowired BookingService bookingService;
    @Autowired EventRepository eventRepository;
    @Autowired SeatRepository seatRepository;
    @Autowired UserRepository userRepository;
    @Autowired SeatHoldRepository seatHoldRepository;

    private Long eventId;
    private List<Long> seatIds;
    private List<Long> userIds;

    @BeforeEach
    @Transactional
    void setup() {
        seatHoldRepository.deleteAll();
        seatRepository.deleteAll();
        eventRepository.deleteAll();
        userRepository.deleteAll();

        Event event = Event.builder()
                .title("Concurrency Test Event")
                .category(EventCategory.MOVIE)
                .status(EventStatus.ON_SALE)
                .startTime(Instant.now().plus(1, ChronoUnit.DAYS))
                .totalSeats(0).availableSeats(0)
                .build();
        List<Seat> seats = new ArrayList<>();
        for (int n = 1; n <= 5; n++) {
            seats.add(Seat.builder()
                    .event(event).rowLabel("A").seatNumber(n)
                    .tier(SeatTier.STANDARD).price(new BigDecimal("10.00"))
                    .status(SeatStatus.AVAILABLE).build());
        }
        event.setSeats(seats);
        event.setTotalSeats(5);
        event.setAvailableSeats(5);
        eventId = eventRepository.save(event).getId();
        seatIds = seatRepository.findByEventIdOrderByRowLabelAscSeatNumberAsc(eventId)
                .stream().map(Seat::getId).toList();

        userIds = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            User u = User.builder()
                    .username("user" + i).email("u" + i + "@x.com")
                    .passwordHash("hash").roles(Set.of(Role.USER)).enabled(true)
                    .build();
            userIds.add(userRepository.save(u).getId());
        }
    }

    @Test
    void shouldAllowOnlyOneOfManyConcurrentHoldsOnSameSeats() throws Exception {
        int parallelism = 20;
        ExecutorService pool = Executors.newFixedThreadPool(parallelism);
        CountDownLatch barrier = new CountDownLatch(1);

        AtomicInteger successes = new AtomicInteger();
        AtomicInteger failures = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < parallelism; i++) {
            Long uid = userIds.get(i);
            futures.add(pool.submit(() -> {
                try {
                    barrier.await();
                    HoldRequest req = new HoldRequest();
                    req.setEventId(eventId);
                    req.setSeatIds(List.of(seatIds.get(0), seatIds.get(1)));
                    HoldResponse resp = bookingService.holdSeats(uid, req);
                    if (resp != null) successes.incrementAndGet();
                } catch (BusinessException e) {
                    failures.incrementAndGet();
                } catch (Exception e) {
                    failures.incrementAndGet();
                }
                return null;
            }));
        }
        barrier.countDown();
        for (Future<?> f : futures) f.get(30, TimeUnit.SECONDS);
        pool.shutdown();

        assertThat(successes.get())
                .as("exactly one user should successfully hold the contested seats")
                .isEqualTo(1);
        assertThat(failures.get()).isEqualTo(parallelism - 1);

        // The two contested seats must be HELD; others remain AVAILABLE
        List<Seat> after = seatRepository.findAllById(seatIds);
        long held = after.stream().filter(s -> s.getStatus() == SeatStatus.HELD).count();
        long available = after.stream().filter(s -> s.getStatus() == SeatStatus.AVAILABLE).count();
        assertThat(held).isEqualTo(2);
        assertThat(available).isEqualTo(3);
    }

    @Test
    void shouldAllowDisjointParallelBookings() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(5);
        List<Future<HoldResponse>> futures = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                HoldRequest req = new HoldRequest();
                req.setEventId(eventId);
                req.setSeatIds(List.of(seatIds.get(idx)));
                return bookingService.holdSeats(userIds.get(idx), req);
            }));
        }
        for (Future<HoldResponse> f : futures) {
            assertThat(f.get(15, TimeUnit.SECONDS)).isNotNull();
        }
        pool.shutdown();

        List<Seat> after = seatRepository.findAllById(seatIds);
        assertThat(after.stream().allMatch(s -> s.getStatus() == SeatStatus.HELD)).isTrue();
    }
}
