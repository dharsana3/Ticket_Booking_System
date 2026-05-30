package com.booking.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app.booking")
@Getter
@Setter
public class BookingProperties {
    /** Time a seat hold remains active before being released automatically. */
    private int holdDurationSeconds = 300;
    /** How often the cleanup scheduler runs. */
    private long cleanupIntervalMs = 30_000;
    /** Hard cap on seats per booking. */
    private int maxSeatsPerBooking = 10;
}
