package com.cubetech.eventregistration.controller;

import com.cubetech.eventregistration.dto.ApiDtos.*;
import com.cubetech.eventregistration.service.EventService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class PublicController {
    private final EventService events;

    public PublicController(EventService events) { this.events = events; }

    @GetMapping("/events")
    List<EventSummary> upcoming() { return events.upcoming(); }

    @GetMapping("/events/{id}")
    EventSummary details(@PathVariable long id) { return events.details(id); }

    @PostMapping("/events/{id}/registrations")
    ResponseEntity<Ticket> register(@PathVariable long id, @Valid @RequestBody RegistrationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
            .body(events.register(id, request));
    }

    @PostMapping("/tickets/lookup")
    ResponseEntity<Ticket> lookup(@Valid @RequestBody TicketLookup request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(events.lookup(request));
    }

    @PostMapping("/tickets/cancel")
    ResponseEntity<Ticket> cancel(@Valid @RequestBody TicketCancellation request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(events.cancelOwn(request));
    }
}
