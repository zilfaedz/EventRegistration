package com.cubetech.eventregistration.service;

import com.cubetech.eventregistration.entity.Registration.Status;
import com.cubetech.eventregistration.repository.RegistrationRepository;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

record RegistrationCounts(long confirmed, long checkedIn, long waitlisted, long cancelled) {
    private static final RegistrationCounts EMPTY = new RegistrationCounts(0, 0, 0, 0);

    long occupied() { return confirmed + checkedIn; }

    static RegistrationCounts forEvent(RegistrationRepository registrations, long eventId) {
        return forEvents(registrations, List.of(eventId)).getOrDefault(eventId, EMPTY);
    }

    static Map<Long, RegistrationCounts> forEvents(RegistrationRepository registrations, List<Long> eventIds) {
        if (eventIds.isEmpty()) return Map.of();

        Map<Long, Map<Status, Long>> grouped = new HashMap<>();
        for (var row : registrations.countByEventAndStatus(eventIds)) {
            grouped.computeIfAbsent(row.getEventId(), id -> new EnumMap<>(Status.class))
                .put(row.getStatus(), row.getTotal());
        }

        Map<Long, RegistrationCounts> counts = new HashMap<>();
        for (long eventId : eventIds) {
            var statuses = grouped.getOrDefault(eventId, Map.of());
            counts.put(eventId, new RegistrationCounts(statuses.getOrDefault(Status.CONFIRMED, 0L),
                statuses.getOrDefault(Status.CHECKED_IN, 0L), statuses.getOrDefault(Status.WAITLISTED, 0L),
                statuses.getOrDefault(Status.CANCELLED, 0L)));
        }
        return counts;
    }
}
