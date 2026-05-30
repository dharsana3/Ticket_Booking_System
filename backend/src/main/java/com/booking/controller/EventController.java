package com.booking.controller;

import com.booking.dto.event.EventResponse;
import com.booking.model.enums.EventCategory;
import com.booking.model.enums.EventStatus;
import com.booking.service.EventService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/events")
@RequiredArgsConstructor
public class EventController {

    private final EventService eventService;

    @GetMapping
    public ResponseEntity<Page<EventResponse>> list(
            @RequestParam(required = false) EventCategory category,
            @RequestParam(required = false) EventStatus status,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(eventService.listEvents(category, status, pageable));
    }

    @GetMapping("/upcoming")
    public ResponseEntity<Page<EventResponse>> upcoming(@PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(eventService.listUpcoming(pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EventResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(eventService.getEvent(id));
    }
}
