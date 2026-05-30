package com.booking.model.entity;

import com.booking.model.enums.HoldStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "seat_holds", indexes = {
        @Index(name = "idx_seat_holds_status_expires", columnList = "status, expires_at"),
        @Index(name = "idx_seat_holds_user", columnList = "user_id"),
        @Index(name = "idx_seat_holds_event", columnList = "event_id"),
        @Index(name = "idx_seat_holds_hold_token", columnList = "hold_token", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SeatHold {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "hold_token", nullable = false, unique = true, length = 64)
    private String holdToken;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_seathold_user"))
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_seathold_event"))
    private Event event;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "seat_hold_seats",
            joinColumns = @JoinColumn(name = "seat_hold_id"),
            inverseJoinColumns = @JoinColumn(name = "seat_id"),
            uniqueConstraints = @UniqueConstraint(name = "uk_hold_seat", columnNames = {"seat_id"}),
            indexes = {
                    @Index(name = "idx_seat_hold_seats_seat", columnList = "seat_id"),
                    @Index(name = "idx_seat_hold_seats_hold", columnList = "seat_hold_id")
            })
    @Builder.Default
    private Set<Seat> seats = new HashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    @Builder.Default
    private HoldStatus status = HoldStatus.ACTIVE;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "released_at")
    private Instant releasedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }
}
