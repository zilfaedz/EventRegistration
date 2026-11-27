package com.cubetech.eventregistration.controller;

import com.cubetech.eventregistration.dto.ApiDtos.*;
import com.cubetech.eventregistration.security.StaffPrincipal;
import com.cubetech.eventregistration.service.EventService;
import com.cubetech.eventregistration.service.EventManagementService;
import com.cubetech.eventregistration.service.AttendeeCsv;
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
    private final EventManagementService management;

    public StaffController(EventService events, StaffService staff, EventManagementService management) {
        this.events = events;
        this.staff = staff;
        this.management = management;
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

    @GetMapping("/events/manage")
    ResponseEntity<List<StaffEvent>> manageEvents() { return privateResponse(management.all()); }

    @GetMapping("/dashboard")
    ResponseEntity<List<StaffEvent>> dashboard() { return privateResponse(management.dashboard()); }

    @GetMapping("/events/{id}")
    ResponseEntity<StaffEvent> event(@PathVariable long id) { return privateResponse(management.details(id)); }

    @PostMapping("/events")
    ResponseEntity<StaffEvent> create(@Valid @RequestBody EventInput input) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
            .body(management.create(input));
    }

    @PutMapping("/events/{id}")
    ResponseEntity<StaffEvent> edit(@PathVariable long id, @Valid @RequestBody EventInput input) {
        return privateResponse(management.edit(id, input));
    }

    @PostMapping("/events/{id}/publish")
    ResponseEntity<StaffEvent> publish(@PathVariable long id) { return privateResponse(management.publish(id)); }

    @PostMapping("/events/{id}/close")
    ResponseEntity<StaffEvent> close(@PathVariable long id) { return privateResponse(management.close(id)); }

    @GetMapping("/events/{id}/check-in-stats")
    ResponseEntity<CheckInStats> checkInStats(@PathVariable long id) {
        return privateResponse(events.checkInStats(id));
    }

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

    @GetMapping(value = "/events/{id}/attendees.csv", produces = "text/csv")
    ResponseEntity<byte[]> export(@PathVariable long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename("event-" + id + "-attendees.csv").build().toString())
            .body(AttendeeCsv.encode(events.exportAttendees(id)));
    }

    @PostMapping("/events/{id}/registrations/{registrationId}/cancel")
    ResponseEntity<Attendee> cancel(@PathVariable long id, @PathVariable long registrationId) {
        return privateResponse(events.cancelAsStaff(id, registrationId));
    }

    @PostMapping("/events/{id}/waitlist/promote-next")
    ResponseEntity<Attendee> promote(@PathVariable long id) { return privateResponse(events.promoteNext(id)); }

    @PostMapping("/events/{id}/registrations/{registrationId}/undo-check-in")
    ResponseEntity<UndoResult> undo(@PathVariable long id, @PathVariable long registrationId,
                                    @AuthenticationPrincipal StaffPrincipal principal) {
        return privateResponse(events.undoCheckIn(id, registrationId, principal.id()));
    }

    private static <T> ResponseEntity<T> privateResponse(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
