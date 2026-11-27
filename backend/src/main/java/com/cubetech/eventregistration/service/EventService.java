package com.cubetech.eventregistration.service;

import com.cubetech.eventregistration.dto.ApiDtos.*;
import com.cubetech.eventregistration.entity.CheckInUndo;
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
    private static final EnumSet<Status> OCCUPYING = EnumSet.of(Status.CONFIRMED, Status.CHECKED_IN);

    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final StaffRepository staff;
    private final CheckInUndoRepository undos;
    private final TicketCodes codes;
    private final Clock clock;

    public EventService(EventRepository events, RegistrationRepository registrations, StaffRepository staff,
                        CheckInUndoRepository undos, TicketCodes codes, Clock clock) {
        this.events = events;
        this.registrations = registrations;
        this.staff = staff;
        this.undos = undos;
        this.codes = codes;
        this.clock = clock;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<EventSummary> upcoming() {
        Instant now = clock.instant();
        var upcoming = events.findByStatusAndEndsAtAfterOrderByStartsAtAsc(Event.PUBLISHED, now);
        var counts = RegistrationCounts.forEvents(registrations, upcoming.stream().map(Event::getId).toList());
        return upcoming.stream().map(event -> summary(event, counts.get(event.getId()), now)).toList();
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public EventSummary details(long eventId) {
        Event event = events.findById(eventId).filter(value -> Event.PUBLISHED.equals(value.getStatus()))
            .orElseThrow(EventService::eventNotFound);
        return summary(event, RegistrationCounts.forEvent(registrations, eventId), clock.instant());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Ticket register(long eventId, RegistrationRequest request) {
        Event event = events.findForUpdate(eventId).filter(value -> Event.PUBLISHED.equals(value.getStatus()))
            .orElseThrow(EventService::eventNotFound);
        Instant now = clock.instant();
        if (!event.getEndsAt().isAfter(now)) {
            throw new RequestFailure(HttpStatus.CONFLICT, "EVENT_ENDED", "This event has ended.");
        }
        String email = normalizeEmail(request.email());
        if (registrations.existsByEventIdAndEmailAndStatusNot(eventId, email, Status.CANCELLED)) {
            throw new RequestFailure(HttpStatus.CONFLICT, "DUPLICATE_EMAIL",
                "This email already has a registration for this event.");
        }
        boolean full = occupied(eventId) >= event.getCapacity();
        boolean waitlisted = full || registrations.existsByEventIdAndStatus(eventId, Status.WAITLISTED);
        if (full && !request.joinWaitlist()) {
            throw new RequestFailure(HttpStatus.CONFLICT, "EVENT_FULL", "This event is full.");
        }
        if (waitlisted && !request.joinWaitlist()) {
            throw new RequestFailure(HttpStatus.CONFLICT, "WAITLIST_ACTIVE", "Open seats are offered to the waitlist.");
        }
        return ticket(registrations.save(new Registration(event, request.fullName(), email,
            request.mobile(), codes.generate(), now, waitlisted)));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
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
            .map(this::ticket).orElseThrow(EventService::ticketNotFound);
    }

    public List<EventChoice> eventChoices() {
        return events.findByStatusNotOrderByStartsAtDesc(Event.DRAFT).stream().map(EventService::choice).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Ticket cancelOwn(TicketCancellation proof) {
        String code = codes.normalize(proof.code());
        String email = normalizeEmail(proof.email());
        long eventId = registrations.eventIdForVerifiedTicket(code, email)
            .orElseThrow(EventService::ticketNotFound);
        lockEvent(eventId);
        Registration registration = registrations.findForUpdate(eventId, code)
            .filter(row -> row.getEmail().equals(email)).orElseThrow(EventService::ticketNotFound);
        cancel(registration);
        return ticket(registration);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Attendee cancelAsStaff(long eventId, long registrationId) {
        lockEvent(eventId);
        Registration registration = lockRegistration(eventId, registrationId);
        cancel(registration);
        return attendee(registration);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Attendee promoteNext(long eventId) {
        Event event = lockEvent(eventId);
        if (!bookable(event, clock.instant())) {
            throw new RequestFailure(HttpStatus.CONFLICT, "PROMOTION_UNAVAILABLE",
                "The event is closed or has ended.");
        }
        if (occupied(eventId) >= event.getCapacity()) {
            throw new RequestFailure(HttpStatus.CONFLICT, "EVENT_FULL", "Free a seat before promoting an attendee.");
        }
        Registration next = registrations.findFirstByEventIdAndStatusOrderByIdAsc(eventId, Status.WAITLISTED)
            .orElseThrow(() -> new RequestFailure(HttpStatus.CONFLICT, "WAITLIST_EMPTY", "The waitlist is empty."));
        next.promote();
        return attendee(next);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CheckInResult checkIn(long eventId, String enteredCode, long staffId) {
        String code = codes.normalize(enteredCode);
        if (!codes.isValid(code)) {
            return invalidTicket();
        }
        Event event = lockEvent(eventId);
        var match = registrations.findForUpdate(eventId, code);
        if (match.isEmpty() || Event.DRAFT.equals(event.getStatus())) {
            return invalidTicket();
        }
        Registration registration = match.get();
        if (registration.getStatus() == Status.CHECKED_IN) {
            return new CheckInResult("ALREADY_CHECKED_IN", null, registration.getCheckedInAt(), stats(eventId));
        }
        if (registration.getStatus() != Status.CONFIRMED) {
            return new CheckInResult(registration.getStatus().name(), null, null, null);
        }
        Instant now = clock.instant();
        if (!LocalDate.ofInstant(now, MANILA).equals(LocalDate.ofInstant(event.getStartsAt(), MANILA))) {
            return new CheckInResult("WRONG_DAY", null, null, null);
        }
        Instant checkedInAt = now.truncatedTo(ChronoUnit.MICROS);
        registration.checkIn(staff.getReferenceById(staffId), checkedInAt);
        return new CheckInResult("CHECKED_IN", registration.getFullName(), checkedInAt, stats(eventId));
    }

    public CheckInStats checkInStats(long eventId) {
        events.findById(eventId).orElseThrow(EventService::eventNotFound);
        return stats(eventId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UndoResult undoCheckIn(long eventId, long registrationId, long staffId) {
        lockEvent(eventId);
        Registration registration = lockRegistration(eventId, registrationId);
        if (registration.getStatus() != Status.CHECKED_IN) {
            throw new RequestFailure(HttpStatus.CONFLICT, "NOT_CHECKED_IN", "This attendee is not checked in.");
        }
        var actor = staff.getReferenceById(staffId);
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        undos.save(new CheckInUndo(registration, actor, now));
        registration.undoCheckIn();
        return new UndoResult(registrationId, new StaffIdentity(staffId, actor.getName(), actor.getUsername()), now);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AttendeePage attendees(long eventId, String search, int page, int size) {
        Event event = events.findById(eventId).orElseThrow(EventService::eventNotFound);
        var matches = registrations.search(eventId, search.strip().toLowerCase(Locale.ROOT),
            codes.normalize(search), PageRequest.of(page, size));
        List<Attendee> rows = matches.stream().map(EventService::attendee).toList();
        RegistrationCounts count = RegistrationCounts.forEvent(registrations, eventId);
        return new AttendeePage(choice(event), event.getCapacity(), count.occupied(), count.checkedIn(),
            count.confirmed(), count.waitlisted(), count.cancelled(),
            bookable(event, clock.instant()) && count.occupied() < event.getCapacity() && count.waitlisted() > 0,
            rows, page, matches.getTotalPages());
    }

    public List<Attendee> exportAttendees(long eventId) {
        if (!events.existsById(eventId)) throw eventNotFound();
        return registrations.findAllByEventIdOrderByRegisteredAtDescIdDesc(eventId).stream()
            .map(EventService::attendee).toList();
    }

    private EventSummary summary(Event event, RegistrationCounts count, Instant now) {
        long left = event.getCapacity() - count.occupied();
        String bookingStatus = !event.getEndsAt().isAfter(now) ? "ENDED"
            : left <= 0 ? "FULL" : count.waitlisted() > 0 ? "WAITLIST_ONLY" : "OPEN";
        return new EventSummary(event.getId(), event.getTitle(), event.getDescription(), event.getVenue(),
            event.getStartsAt(), event.getEndsAt(), event.getCapacity(), left, bookingStatus);
    }

    private static boolean bookable(Event event, Instant now) {
        return Event.PUBLISHED.equals(event.getStatus()) && event.getEndsAt().isAfter(now);
    }

    private Event lockEvent(long id) {
        return events.findForUpdate(id).orElseThrow(EventService::eventNotFound);
    }

    private Registration lockRegistration(long eventId, long registrationId) {
        return registrations.findByEventIdAndId(eventId, registrationId).orElseThrow(EventService::ticketNotFound);
    }

    private void cancel(Registration registration) {
        if (registration.getStatus() == Status.CHECKED_IN) {
            throw new RequestFailure(HttpStatus.CONFLICT, "CANNOT_CANCEL_CHECKED_IN",
                "A checked-in registration cannot be cancelled.");
        }
        if (registration.getStatus() != Status.CANCELLED) registration.cancel(clock.instant());
    }

    private CheckInStats stats(long id) {
        RegistrationCounts count = RegistrationCounts.forEvent(registrations, id);
        return new CheckInStats(count.occupied(), count.checkedIn());
    }

    private long occupied(long eventId) {
        return registrations.countByEventIdAndStatusIn(eventId, OCCUPYING);
    }

    private static String normalizeEmail(String value) { return value.strip().toLowerCase(Locale.ROOT); }

    private static EventChoice choice(Event event) {
        return new EventChoice(event.getId(), event.getTitle(), event.getStartsAt());
    }

    private Ticket ticket(Registration registration) {
        Event event = registration.getEvent();
        Long position = registration.getStatus() == Status.WAITLISTED
            ? registrations.countByEventIdAndStatusAndIdLessThan(event.getId(), Status.WAITLISTED,
                registration.getId()) + 1 : null;
        return new Ticket(registration.getTicketCode(), registration.getFullName(), registration.getStatus().name(),
            event.getId(), event.getTitle(), event.getVenue(), event.getStartsAt(), event.getEndsAt(), position);
    }

    private static Attendee attendee(Registration row) {
        return new Attendee(row.getId(), row.getFullName(), row.getEmail(), row.getMobile(),
            row.getTicketCode(), row.getRegisteredAt(), row.getStatus().name());
    }

    private static CheckInResult invalidTicket() {
        return new CheckInResult("INVALID_TICKET", null, null, null);
    }

    static RequestFailure eventNotFound() {
        return new RequestFailure(HttpStatus.NOT_FOUND, "EVENT_NOT_FOUND", "Event not found.");
    }

    private static RequestFailure ticketNotFound() {
        return new RequestFailure(HttpStatus.NOT_FOUND, "TICKET_NOT_FOUND", "Ticket not found.");
    }
}
