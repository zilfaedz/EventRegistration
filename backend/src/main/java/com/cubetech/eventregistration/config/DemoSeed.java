package com.cubetech.eventregistration.config;

import com.cubetech.eventregistration.entity.*;
import com.cubetech.eventregistration.repository.*;
import com.cubetech.eventregistration.service.TicketCodes;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import static com.cubetech.eventregistration.EventRegistrationApplication.MANILA;

@Component
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class DemoSeed implements ApplicationRunner {
    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final StaffRepository staff;
    private final TicketCodes codes;
    private final Clock clock;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;
    private final String date;

    public DemoSeed(EventRepository events, RegistrationRepository registrations, StaffRepository staff,
                    TicketCodes codes, Clock clock, PasswordEncoder passwordEncoder,
                    @Value("${app.demo.username}") String username, @Value("${app.demo.password}") String password,
                    @Value("${app.demo.date}") String date) {
        this.events = events;
        this.registrations = registrations;
        this.staff = staff;
        this.codes = codes;
        this.clock = clock;
        this.passwordEncoder = passwordEncoder;
        this.username = username.strip().toLowerCase(Locale.ROOT);
        this.password = password;
        this.date = date;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments ignored) {
        if (username.isBlank() || password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Configure a demo username and a password of at least 12 characters and at most 72 bytes.");
        }
        LocalDate eventDay = date.isBlank() ? LocalDate.now(clock.withZone(MANILA)) : LocalDate.parse(date);
        if (events.findByDemoKey("cebu-dev-meetup").isEmpty()) {
            events.save(new Event("Cebu Dev Meetup 2026",
                "Meet local developers and exchange practical lessons from building software in Cebu.",
                "Ayala Center Cebu, Function Room 2", at(eventDay, 18, 0), at(eventDay, 23, 59), 30, "cebu-dev-meetup"));
        }
        if (events.findByDemoKey("cebu-workshop").isEmpty()) {
            LocalDate workshopDay = eventDay.plusDays(3);
            Event workshop = events.save(new Event("Cebu Community Workshop",
                "Bring a laptop for a hands-on evening of building and sharing small web projects.",
                "Cebu City", at(workshopDay, 18, 0), at(workshopDay, 20, 0), 3, "cebu-workshop"));
            for (int index = 1; index <= workshop.getCapacity(); index++) {
                registrations.save(new Registration(workshop, "Demo Attendee " + index,
                    "workshop-" + index + "@example.test", "0990000000" + index, codes.generate(), clock.instant()));
            }
        }
        if (staff.findByUsername(username).isEmpty()) {
            staff.save(new StaffUser("Demo Staff", username, passwordEncoder.encode(password)));
        }
    }

    private static Instant at(LocalDate date, int hour, int minute) {
        return date.atTime(hour, minute).atZone(MANILA).toInstant();
    }
}
