-- ============================================================================
-- Ticket Booking System — MySQL Schema
-- ============================================================================
-- This file is for reference and standalone provisioning. The Spring Boot app
-- will auto-create/update these tables via Hibernate `ddl-auto: update` on
-- first run, but for production deployments you'll want to apply the schema
-- explicitly (e.g. via Flyway/Liquibase) and set `ddl-auto: validate`.
--
-- All tables use InnoDB so we have row-level locking for SELECT ... FOR UPDATE,
-- and utf8mb4 to support full Unicode in titles, descriptions, etc.
-- ============================================================================

CREATE DATABASE IF NOT EXISTS ticket_booking
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE ticket_booking;

SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------------------------------------------------------
-- users
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    username        VARCHAR(64)  NOT NULL,
    email           VARCHAR(128) NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    full_name       VARCHAR(128),
    phone_number    VARCHAR(32),
    enabled         BIT(1)       NOT NULL DEFAULT b'1',
    locked_until    DATETIME(6)  NULL,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                                ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY idx_users_email (email),
    UNIQUE KEY idx_users_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS user_roles (
    user_id   BIGINT      NOT NULL,
    role      VARCHAR(32) NOT NULL,
    KEY idx_user_roles_user_id (user_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------------------------------------------------------
-- events
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS events (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    title            VARCHAR(200)  NOT NULL,
    description      VARCHAR(2000),
    venue            VARCHAR(200),
    poster_url       VARCHAR(500),
    category         VARCHAR(32)   NOT NULL,
    status           VARCHAR(32)   NOT NULL,
    start_time       DATETIME(6)   NOT NULL,
    end_time         DATETIME(6),
    total_seats      INT           NOT NULL,
    available_seats  INT           NOT NULL,
    version          BIGINT        NOT NULL DEFAULT 0,
    created_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                                  ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_events_status (status),
    KEY idx_events_start_time (start_time),
    KEY idx_events_category (category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------------------------------------------------------
-- seats
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS seats (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    event_id     BIGINT        NOT NULL,
    row_label    VARCHAR(8)    NOT NULL,
    seat_number  INT           NOT NULL,
    tier         VARCHAR(32)   NOT NULL,
    price        DECIMAL(10,2) NOT NULL,
    status       VARCHAR(32)   NOT NULL,
    version      BIGINT        NOT NULL DEFAULT 0,
    created_at   DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at   DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                              ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_seat_event_row_number (event_id, row_label, seat_number),
    KEY idx_seats_event_status (event_id, status),
    KEY idx_seats_event (event_id),
    CONSTRAINT fk_seat_event FOREIGN KEY (event_id) REFERENCES events(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------------------------------------------------------
-- seat_holds
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS seat_holds (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    hold_token  VARCHAR(64)  NOT NULL,
    user_id     BIGINT       NOT NULL,
    event_id    BIGINT       NOT NULL,
    status      VARCHAR(32)  NOT NULL,
    expires_at  DATETIME(6)  NOT NULL,
    released_at DATETIME(6),
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY idx_seat_holds_hold_token (hold_token),
    KEY idx_seat_holds_status_expires (status, expires_at),
    KEY idx_seat_holds_user (user_id),
    KEY idx_seat_holds_event (event_id),
    CONSTRAINT fk_seathold_user  FOREIGN KEY (user_id)  REFERENCES users(id),
    CONSTRAINT fk_seathold_event FOREIGN KEY (event_id) REFERENCES events(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS seat_hold_seats (
    seat_hold_id BIGINT NOT NULL,
    seat_id      BIGINT NOT NULL,
    PRIMARY KEY (seat_hold_id, seat_id),
    UNIQUE KEY uk_hold_seat (seat_id),
    KEY idx_seat_hold_seats_seat (seat_id),
    KEY idx_seat_hold_seats_hold (seat_hold_id),
    CONSTRAINT fk_sh_seats_hold FOREIGN KEY (seat_hold_id) REFERENCES seat_holds(id) ON DELETE CASCADE,
    CONSTRAINT fk_sh_seats_seat FOREIGN KEY (seat_id)      REFERENCES seats(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------------------------------------------------------
-- bookings
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS bookings (
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    booking_reference VARCHAR(32)   NOT NULL,
    user_id           BIGINT        NOT NULL,
    event_id          BIGINT        NOT NULL,
    status            VARCHAR(32)   NOT NULL,
    total_amount      DECIMAL(12,2) NOT NULL,
    seat_count        INT           NOT NULL,
    confirmed_at      DATETIME(6),
    cancelled_at      DATETIME(6),
    version           BIGINT        NOT NULL DEFAULT 0,
    created_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                                   ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY idx_bookings_reference (booking_reference),
    KEY idx_bookings_user (user_id),
    KEY idx_bookings_event (event_id),
    KEY idx_bookings_status (status),
    CONSTRAINT fk_booking_user  FOREIGN KEY (user_id)  REFERENCES users(id),
    CONSTRAINT fk_booking_event FOREIGN KEY (event_id) REFERENCES events(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS booking_seats (
    booking_id BIGINT NOT NULL,
    seat_id    BIGINT NOT NULL,
    PRIMARY KEY (booking_id, seat_id),
    KEY idx_booking_seats_booking (booking_id),
    KEY idx_booking_seats_seat (seat_id),
    CONSTRAINT fk_bs_booking FOREIGN KEY (booking_id) REFERENCES bookings(id) ON DELETE CASCADE,
    CONSTRAINT fk_bs_seat    FOREIGN KEY (seat_id)    REFERENCES seats(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------------------------------------------------------
-- payments
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS payments (
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    booking_id        BIGINT        NOT NULL,
    transaction_id    VARCHAR(64)   NOT NULL,
    amount            DECIMAL(12,2) NOT NULL,
    currency          VARCHAR(8)    NOT NULL DEFAULT 'USD',
    status            VARCHAR(32)   NOT NULL,
    payment_method    VARCHAR(32),
    gateway_reference VARCHAR(128),
    failure_reason    VARCHAR(500),
    completed_at      DATETIME(6),
    created_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                                   ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY idx_payments_txn (transaction_id),
    UNIQUE KEY uk_payments_booking (booking_id),
    KEY idx_payments_status (status),
    CONSTRAINT fk_payment_booking FOREIGN KEY (booking_id) REFERENCES bookings(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================================
-- Tuning recommendations
-- ----------------------------------------------------------------------------
-- 1.  innodb_lock_wait_timeout — keep low (e.g. 5s) so the app can fail fast
--     and surface "EVENT_BUSY" rather than locking up Tomcat threads.
-- 2.  Use READ_COMMITTED isolation; the app relies on pessimistic row locks.
-- 3.  Monitor `seat_holds.status_expires_at` index — most cleanup queries
--     hit that path.
-- ============================================================================
