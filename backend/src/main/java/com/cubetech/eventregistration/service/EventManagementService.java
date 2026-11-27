package com.cubetech.eventregistration.service;

import com.cubetech.eventregistration.dto.ApiDtos.EventInput;
import com.cubetech.eventregistration.dto.ApiDtos.StaffEvent;
import com.cubetech.eventregistration.entity.Event;
import com.cubetech.eventregistration.repository.CheckInUndoRepository;
import com.cubetech.eventregistration.repository.EventRepository;
import com.cubetech.eventregistration.repository.RegistrationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.cubetech.eventregistration.EventRegistrationApplication.MANILA;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class EventManagementService {
    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final CheckInUndoRepository undos;
    private final Clock clock;

    public EventManagementService(EventRepository events, RegistrationRepository registrations,
                                  CheckInUndoRepository undos, Clock clock) {
        this.events = events;
        this.registrations = registrations;
        this.undos = undos;
        this.clock = clock;
    }

    public List<StaffEvent> all() {
        return summarize(events.findAllByOrderByStartsAtDesc(), clock.instant());
    }

    public List<StaffEvent> dashboard() {
        Instant now = clock.instant();
        return summarize(events.findByStatusNotAndEndsAtAfterOrderByStartsAtAsc(Event.DRAFT, now), now);
    }

    public StaffEvent details(long id) {
        return snapshot(events.findById(id).orElseThrow(EventService::eventNotFound));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public StaffEvent create(EventInput input) {
        Schedule schedule = schedule(input);
        return snapshot(events.save(new Event(input.title(), input.description(), input.venue(),
            schedule.start(), schedule.end(), input.capacity(), null)));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public StaffEvent edit(long id, EventInput input) {
        Schedule schedule = schedule(input);
        Event event = lock(id);
        RegistrationCounts count = RegistrationCounts.forEvent(registrations, id);
        if (input.capacity() < count.occupied()) {
            throw new RequestFailure(HttpStatus.CONFLICT, "CAPACITY_BELOW_OCCUPANCY",
                "Capacity must cover the " + count.occupied() + " active seats.",
                Map.of("capacity", "Enter " + count.occupied() + " or more."));
        }
        boolean dateChanged = !input.date().equals(LocalDate.ofInstant(event.getStartsAt(), MANILA));
        if (dateChanged && (count.checkedIn() > 0 || undos.existsByRegistrationEventId(id))) {
            throw new RequestFailure(HttpStatus.CONFLICT, "EVENT_DAY_LOCKED",
                "The event date cannot change after check-in has begun.",
                Map.of("date", "Keep the original event date."));
        }
        event.edit(input.title(), input.description(), input.venue(), schedule.start(), schedule.end(), input.capacity());
        return view(event, count, clock.instant());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public StaffEvent publish(long id) {
        Event event = lock(id);
        if (Event.PUBLISHED.equals(event.getStatus())) return snapshot(event);
        if (!Event.DRAFT.equals(event.getStatus()) || !event.getEndsAt().isAfter(clock.instant())) {
            throw new RequestFailure(HttpStatus.CONFLICT, "EVENT_CANNOT_PUBLISH",
                "Only a draft event that has not ended can be published.");
        }
        event.publish();
        return snapshot(event);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public StaffEvent close(long id) {
        Event event = lock(id);
        if (Event.CLOSED.equals(event.getStatus())) return snapshot(event);
        if (!Event.PUBLISHED.equals(event.getStatus())) {
            throw new RequestFailure(HttpStatus.CONFLICT, "EVENT_CANNOT_CLOSE",
                "Only a published event can be closed.");
        }
        event.close();
        return snapshot(event);
    }

    private Event lock(long id) {
        return events.findForUpdate(id).orElseThrow(EventService::eventNotFound);
    }

    private StaffEvent snapshot(Event event) {
        return view(event, RegistrationCounts.forEvent(registrations, event.getId()), clock.instant());
    }

    private List<StaffEvent> summarize(List<Event> rows, Instant now) {
        var counts = RegistrationCounts.forEvents(registrations, rows.stream().map(Event::getId).toList());
        return rows.stream().map(event -> view(event, counts.get(event.getId()), now)).toList();
    }

    private static StaffEvent view(Event event, RegistrationCounts count, Instant now) {
        return new StaffEvent(event.getId(), event.getTitle(), event.getDescription(), event.getVenue(),
            event.getStartsAt(), event.getEndsAt(), event.getCapacity(), event.getStatus(), count.occupied(),
            count.confirmed(), count.waitlisted(), count.cancelled(), count.checkedIn(),
            now.isBefore(event.getStartsAt()) ? null : count.confirmed());
    }

    private static Schedule schedule(EventInput input) {
        if (!input.endTime().isAfter(input.startTime())) {
            throw new RequestFailure(HttpStatus.BAD_REQUEST, "INVALID_EVENT_TIME",
                "End time must be after start time.", Map.of("endTime", "Choose a time after the start time."));
        }
        return new Schedule(input.date().atTime(input.startTime()).atZone(MANILA).toInstant(),
            input.date().atTime(input.endTime()).atZone(MANILA).toInstant());
    }

    private record Schedule(Instant start, Instant end) {}
}
