package com.cubetech.eventregistration.service;

import com.cubetech.eventregistration.dto.ApiDtos.*;
import com.cubetech.eventregistration.entity.Event;
import com.cubetech.eventregistration.entity.Registration;
import com.cubetech.eventregistration.entity.Registration.Status;
import com.cubetech.eventregistration.repository.*;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.cubetech.eventregistration.EventRegistrationApplication.MANILA;

@Service
@Transactional(readOnly = true)
public class EventService {
    private static final String PUBLISHED = "PUBLISHED";
    private static final EnumSet<Status> OCCUPYING = EnumSet.of(Status.CONFIRMED, Status.CHECKED_IN);

    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final StaffRepository staff;
    private final TicketCodes codes;
    private final Clock clock;

    public EventService(EventRepository events, RegistrationRepository registrations, StaffRepository staff,
                        TicketCodes codes, Clock clock) {
        this.events = events;
        this.registrations = registrations;
        this.staff = staff;
        this.codes = codes;
        this.clock = clock;
    }

    public List<EventSummary> upcoming() {
        Instant now = clock.instant();
        return events.findByStatusAndEndsAtAfterOrderByStartsAtAsc(PUBLISHED, now)
            .stream().map(event -> summary(event, now)).toList();
    }

    public EventSummary details(long eventId) {
        Event event = events.findById(eventId).filter(value -> PUBLISHED.equals(value.getStatus()))
            .orElseThrow(EventService::eventNotFound);
        return summary(event, clock.instant());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Ticket register(long eventId, RegistrationRequest request) {
        Event event = events.findForUpdate(eventId).filter(value -> PUBLISHED.equals(value.getStatus()))
            .orElseThrow(EventService::eventNotFound);
        Instant now = clock.instant();
        if (!event.getEndsAt().isAfter(now)) {
            throw new RequestFailure(HttpStatus.CONFLICT, "EVENT_ENDED", "This event has ended.");
        }
        String email = normalizeEmail(request.email());
        if (registrations.existsByEventIdAndEmailAndStatusIn(eventId, email, OCCUPYING)) {
            throw new RequestFailure(HttpStatus.CONFLICT, "DUPLICATE_EMAIL",
                "This email already has a registration for this event.");
        }
        if (occupied(eventId) >= event.getCapacity()) {
            throw new RequestFailure(HttpStatus.CONFLICT, "EVENT_FULL", "This event is full.");
        }
        return ticket(registrations.save(new Registration(event, request.fullName(), email,
            request.mobile(), codes.generate(), now)));
    }

    public Ticket lookup(TicketLookup proof) {
        String code = codes.normalize(proof.code());
        boolean usingEmail = proof.email() != null && !proof.email().isBlank();
        boolean usingMobile = proof.mobile() != null && !proof.mobile().isBlank();
        if (!codes.isValid(code) || usingEmail == usingMobile) {
            throw ticketNotFound();
        }
        return registrations.findByTicketCode(code)
            .filter(row -> usingEmail ? row.getEmail().equals(normalizeEmail(proof.email()))
                                      : row.getMobile().equals(proof.mobile().strip()))
            .map(EventService::ticket).orElseThrow(EventService::ticketNotFound);
    }

    public List<EventChoice> eventChoices() {
        return events.findAllByOrderByStartsAtDesc().stream().map(EventService::choice).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CheckInResult checkIn(long eventId, String enteredCode, long staffId) {
        String code = codes.normalize(enteredCode);
        if (!codes.isValid(code)) {
            return invalidTicket();
        }
        Event event = events.findForUpdate(eventId).orElseThrow(EventService::eventNotFound);
        var match = registrations.findForUpdate(eventId, code);
        if (match.isEmpty()) {
            return invalidTicket();
        }
        Registration registration = match.get();
        if (registration.getStatus() == Status.CHECKED_IN) {
            return new CheckInResult("ALREADY_CHECKED_IN", null, registration.getCheckedInAt());
        }
        Instant now = clock.instant();
        if (!LocalDate.ofInstant(now, MANILA).equals(LocalDate.ofInstant(event.getStartsAt(), MANILA))) {
            return new CheckInResult("WRONG_DAY", null, null);
        }
        Instant checkedInAt = now.truncatedTo(ChronoUnit.MICROS);
        registration.checkIn(staff.getReferenceById(staffId), checkedInAt);
        return new CheckInResult("CHECKED_IN", registration.getFullName(), checkedInAt);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AttendeePage attendees(long eventId, String search, int page, int size) {
        Event event = events.findById(eventId).orElseThrow(EventService::eventNotFound);
        var matches = registrations.search(eventId, search.strip().toLowerCase(Locale.ROOT),
            codes.normalize(search), PageRequest.of(page, size));
        List<Attendee> rows = matches.stream().map(row -> new Attendee(row.getFullName(), row.getEmail(),
            row.getMobile(), row.getTicketCode(), row.getRegisteredAt(), row.getStatus().name())).toList();
        return new AttendeePage(choice(event), event.getCapacity(), occupied(eventId),
            registrations.countByEventIdAndStatus(eventId, Status.CHECKED_IN),
            rows, page, matches.getTotalPages());
    }

    private EventSummary summary(Event event, Instant now) {
        long left = event.getCapacity() - occupied(event.getId());
        String bookingStatus = !event.getEndsAt().isAfter(now) ? "ENDED" : left == 0 ? "FULL" : "OPEN";
        return new EventSummary(event.getId(), event.getTitle(), event.getDescription(), event.getVenue(),
            event.getStartsAt(), event.getEndsAt(), event.getCapacity(), left, bookingStatus);
    }

    private long occupied(long eventId) {
        return registrations.countByEventIdAndStatusIn(eventId, OCCUPYING);
    }

    private static String normalizeEmail(String value) { return value.strip().toLowerCase(Locale.ROOT); }

    private static EventChoice choice(Event event) {
        return new EventChoice(event.getId(), event.getTitle(), event.getStartsAt());
    }

    private static Ticket ticket(Registration registration) {
        Event event = registration.getEvent();
        return new Ticket(registration.getTicketCode(), registration.getFullName(), registration.getStatus().name(),
            event.getId(), event.getTitle(), event.getVenue(), event.getStartsAt(), event.getEndsAt());
    }

    private static CheckInResult invalidTicket() {
        return new CheckInResult("INVALID_TICKET", null, null);
    }

    private static RequestFailure eventNotFound() {
        return new RequestFailure(HttpStatus.NOT_FOUND, "EVENT_NOT_FOUND", "Event not found.");
    }

    private static RequestFailure ticketNotFound() {
        return new RequestFailure(HttpStatus.NOT_FOUND, "TICKET_NOT_FOUND", "Ticket not found.");
    }
}
