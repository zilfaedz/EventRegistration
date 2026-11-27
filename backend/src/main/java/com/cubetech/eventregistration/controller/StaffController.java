package com.cubetech.eventregistration.controller;

import com.cubetech.eventregistration.dto.ApiDtos.*;
import com.cubetech.eventregistration.security.StaffPrincipal;
import com.cubetech.eventregistration.service.EventService;
import com.cubetech.eventregistration.service.StaffService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/staff")
public class StaffController {
    private final EventService events;
    private final StaffService staff;

    public StaffController(EventService events, StaffService staff) {
        this.events = events;
        this.staff = staff;
    }

    @PostMapping("/auth/login")
    ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return privateResponse(staff.login(request));
    }

    @GetMapping("/auth/me")
    ResponseEntity<StaffIdentity> me(@AuthenticationPrincipal StaffPrincipal principal) {
        return privateResponse(staff.identity(principal));
    }

    @GetMapping("/events")
    ResponseEntity<List<EventChoice>> events() { return privateResponse(events.eventChoices()); }

    @PostMapping("/events/{id}/check-ins")
    ResponseEntity<CheckInResult> checkIn(@PathVariable long id, @Valid @RequestBody CheckInRequest request,
                                          @AuthenticationPrincipal StaffPrincipal principal) {
        return privateResponse(events.checkIn(id, request.code(), principal.id()));
    }

    @GetMapping("/events/{id}/attendees")
    ResponseEntity<AttendeePage> attendees(@PathVariable long id,
        @RequestParam(defaultValue = "") @Size(max = 120) String q,
        @RequestParam(defaultValue = "0") @Min(0) @Max(100000) int page,
        @RequestParam(defaultValue = "25") @Min(1) @Max(100) int size) {
        return privateResponse(events.attendees(id, q, page, size));
    }

    private static <T> ResponseEntity<T> privateResponse(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
