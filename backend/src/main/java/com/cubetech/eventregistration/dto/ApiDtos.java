package com.cubetech.eventregistration.dto;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

public final class ApiDtos {
    private ApiDtos() {}

    public record EventSummary(long id, String title, String description, String venue,
        Instant startsAt, Instant endsAt, int capacity, long spotsLeft, String bookingStatus) {}

    public record EventChoice(long id, String title, Instant startsAt) {}

    public record EventInput(
        @NotBlank(message = "Enter an event title.") @Size(max = 160) String title,
        @NotBlank(message = "Enter a description.") @Size(max = 2000) String description,
        @NotBlank(message = "Enter a venue.") @Size(max = 255) String venue,
        @NotNull(message = "Choose a date.") LocalDate date,
        @NotNull(message = "Choose a start time.") LocalTime startTime,
        @NotNull(message = "Choose an end time.") LocalTime endTime,
        @NotNull(message = "Enter a capacity.") @Min(value = 1, message = "Capacity must be at least 1.") Integer capacity) {
        public EventInput {
            title = strip(title);
            description = strip(description);
            venue = strip(venue);
        }
    }

    public record StaffEvent(long id, String title, String description, String venue, Instant startsAt,
        Instant endsAt, int capacity, String status, long registered, long confirmed,
        long waitlisted, long cancelled, long checkedIn, Long noShows) {}

    public record RegistrationRequest(
        @NotBlank(message = "Enter your full name.") @Size(max = 120) String fullName,
        @NotBlank(message = "Enter your email address.")
        @Email(message = "Enter a valid email address.") @Size(max = 254) String email,
        @NotBlank(message = "Enter your mobile number.")
        @Pattern(regexp = "09[0-9]{9}", message = "Use 11 digits starting with 09.") String mobile,
        boolean joinWaitlist) {
        public RegistrationRequest {
            fullName = strip(fullName);
            email = strip(email);
            mobile = strip(mobile);
        }
    }

    public record TicketLookup(@Size(max = 80) String code, @Size(max = 254) String email,
                               @Size(max = 20) String mobile) {}

    public record TicketCancellation(@NotBlank @Size(max = 80) String code,
        @NotBlank @Email @Size(max = 254) String email) {}

    public record Ticket(String code, String fullName, String status, long eventId,
        String eventTitle, String venue, Instant startsAt, Instant endsAt, Long waitlistPosition) {}

    public record LoginRequest(@NotBlank @Size(max = 80) String username,
                               @NotBlank @Size(max = 72) String password) {}

    public record StaffIdentity(long id, String name, String username) {}
    public record LoginResponse(String token, StaffIdentity staff) {}
    public record CheckInRequest(@NotBlank @Size(max = 80) String code) {}
    public record CheckInStats(long registered, long checkedIn) {}
    public record CheckInResult(String outcome, String attendeeName, Instant checkedInAt, CheckInStats stats) {}
    public record UndoResult(long registrationId, StaffIdentity undoneBy, Instant undoneAt) {}

    public record Attendee(long id, String fullName, String email, String mobile, String ticketCode,
                           Instant registeredAt, String status) {}

    public record AttendeePage(EventChoice event, int capacity, long registered, long checkedIn,
                              long confirmed, long waitlisted, long cancelled, boolean canPromote,
                              List<Attendee> attendees, int page, int totalPages) {}

    public record ErrorResponse(String code, String message, Map<String, String> fieldErrors) {}

    private static String strip(String value) { return value == null ? null : value.strip(); }
}
