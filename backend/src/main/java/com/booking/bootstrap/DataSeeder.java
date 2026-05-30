package com.booking.bootstrap;

import com.booking.model.entity.Event;
import com.booking.model.entity.Seat;
import com.booking.model.entity.User;
import com.booking.model.enums.*;
import com.booking.repository.EventRepository;
import com.booking.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Bootstraps a default admin account + a couple of demo events the first time
 * the app starts. Safe to run on every startup: skips if data already exists.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final EventRepository eventRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() == 0) {
            seedUsers();
        }
        if (eventRepository.count() == 0) {
            seedEvents();
        }
    }

    private void seedUsers() {
        User admin = User.builder()
                .username("admin")
                .email("admin@booking.local")
                .passwordHash(passwordEncoder.encode("admin123"))
                .fullName("System Administrator")
                .roles(Set.of(Role.ADMIN, Role.USER))
                .enabled(true)
                .build();
        userRepository.save(admin);

        User demo = User.builder()
                .username("demo")
                .email("demo@booking.local")
                .passwordHash(passwordEncoder.encode("demo1234"))
                .fullName("Demo User")
                .roles(Set.of(Role.USER))
                .enabled(true)
                .build();
        userRepository.save(demo);

        log.info("Seeded users: admin/admin123, demo/demo1234");
    }

    private void seedEvents() {
        eventRepository.save(buildEvent(
                "Inception (IMAX)",
                "A thief who enters the dreams of others to steal their secrets.",
                EventCategory.MOVIE,
                "Grand IMAX Theatre",
                Instant.now().plus(2, ChronoUnit.DAYS),
                Instant.now().plus(2, ChronoUnit.DAYS).plus(3, ChronoUnit.HOURS),
                List.of("A", "B", "C", "D"),
                List.of("E", "F"),
                new BigDecimal("12.50"),
                new BigDecimal("18.00")
        ));

        eventRepository.save(buildEvent(
                "Coldplay – Music of the Spheres",
                "A spectacular live concert experience under the stars.",
                EventCategory.CONCERT,
                "Wembley Stadium",
                Instant.now().plus(7, ChronoUnit.DAYS),
                Instant.now().plus(7, ChronoUnit.DAYS).plus(4, ChronoUnit.HOURS),
                List.of("A", "B", "C"),
                List.of("D", "E", "F", "G"),
                new BigDecimal("75.00"),
                new BigDecimal("125.00")
        ));

        log.info("Seeded {} demo events", eventRepository.count());
    }

    private Event buildEvent(String title, String description, EventCategory category, String venue,
                              Instant start, Instant end,
                              List<String> vipRows, List<String> standardRows,
                              BigDecimal standardPrice, BigDecimal vipPrice) {
        Event event = Event.builder()
                .title(title)
                .description(description)
                .category(category)
                .venue(venue)
                .startTime(start)
                .endTime(end)
                .status(EventStatus.ON_SALE)
                .totalSeats(0)
                .availableSeats(0)
                .build();

        List<Seat> seats = new ArrayList<>();
        for (String row : vipRows) {
            for (int n = 1; n <= 10; n++) {
                seats.add(Seat.builder()
                        .event(event).rowLabel(row).seatNumber(n)
                        .tier(SeatTier.VIP).price(vipPrice)
                        .status(SeatStatus.AVAILABLE).build());
            }
        }
        for (String row : standardRows) {
            for (int n = 1; n <= 12; n++) {
                seats.add(Seat.builder()
                        .event(event).rowLabel(row).seatNumber(n)
                        .tier(SeatTier.STANDARD).price(standardPrice)
                        .status(SeatStatus.AVAILABLE).build());
            }
        }
        event.setSeats(seats);
        event.setTotalSeats(seats.size());
        event.setAvailableSeats(seats.size());
        return event;
    }
}
