package com.cubetech.eventregistration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.cubetech.eventregistration.config.DemoSeed;
import com.cubetech.eventregistration.service.TicketCodes;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import static com.cubetech.eventregistration.EventRegistrationApplication.MANILA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "app.jwt-secret=JnNcT9RPOh2APGS8KlWnndRDkfABLvjNrNb3DZkD70s=",
    "app.demo.enabled=true", "app.demo.username=demo-staff",
    "app.demo.password=local-test-password", "app.demo.date=2026-11-27"
})
@EnabledIfEnvironmentVariable(named = "RUN_POSTGRES_TESTS", matches = "true")
class CoreFlowsIntegrationTest {
    private static final Instant EVENT_DAY = Instant.parse("2026-11-26T16:00:01Z");

    @LocalServerPort int port;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    @Autowired DemoSeed seed;
    @Autowired AtomicReference<Instant> time;

    private final HttpClient http = HttpClient.newHttpClient();
    private long meetup;
    private long workshop;

    @DynamicPropertySource
    static void testDatabase(DynamicPropertyRegistry properties) {
        String url = System.getenv().getOrDefault("TEST_DATABASE_URL",
            "jdbc:postgresql://127.0.0.1:5432/event_registration_test");
        if (!url.matches("jdbc:postgresql://(?:127\\.0\\.0\\.1|localhost):[0-9]+/event_registration_test")) {
            throw new IllegalArgumentException("Use a dedicated local event_registration_test database.");
        }
        properties.add("spring.datasource.url", () -> url);
    }

    @BeforeEach
    void fixtures() {
        time.set(EVENT_DAY);
        db.update("delete from registrations where email not like 'workshop-%@example.test'");
        meetup = db.queryForObject("select id from events where demo_key = 'cebu-dev-meetup'", Long.class);
        workshop = db.queryForObject("select id from events where demo_key = 'cebu-workshop'", Long.class);
    }

    @Test
    void listsDemoEventsAndRejectsFullAndEndedBookings() throws Exception {
        seed.run(new DefaultApplicationArguments());
        var list = call("GET", "/events", null, null).body();
        assertThat(list.size()).isEqualTo(2);
        assertThat(list.get(0).get("venue").asText()).isEqualTo("Ayala Center Cebu, Function Room 2");
        assertThat(list.get(0).get("capacity").asInt()).isEqualTo(30);
        assertThat(list.get(1).get("bookingStatus").asText()).isEqualTo("FULL");
        assertThat(list.get(1).get("spotsLeft").asInt()).isZero();
        var full = register(workshop, "new@example.test");
        assertThat(full.status()).isEqualTo(409);
        assertThat(full.body().get("code").asText()).isEqualTo("EVENT_FULL");

        time.set(Instant.parse("2026-11-28T01:00:00Z"));
        assertThat(call("GET", "/events", null, null).body().size()).isEqualTo(1);
        assertThat(register(meetup, "new@example.test").body().get("code").asText()).isEqualTo("EVENT_ENDED");
    }

    @Test
    void validatesAndFindsOnlyMatchingTickets() throws Exception {
        var bad = call("POST", "/events/" + meetup + "/registrations",
            Map.of("fullName", "", "email", "invalid", "mobile", "0912345678"), null);
        assertThat(bad.status()).isEqualTo(400);
        assertThat(bad.body().get("fieldErrors").size()).isEqualTo(3);
        var ticket = register(meetup, " person@example.test ");
        assertThat(ticket.status()).isEqualTo(201);
        String code = ticket.body().get("code").asText();
        assertThat(code).hasSize(26);
        var duplicate = register(meetup, "PERSON@EXAMPLE.TEST");
        assertThat(duplicate.body().get("code").asText()).isEqualTo("DUPLICATE_EMAIL");

        for (String field : new String[] {"email", "mobile"}) {
            var verified = call("POST", "/tickets/lookup", Map.of("code", code, field,
                field.equals("email") ? "PERSON@example.test" : "09171234567"), null);
            assertThat(verified.status()).isEqualTo(200);
            assertThat(verified.body()).isEqualTo(ticket.body());
            assertThat(verified.cacheControl()).contains("no-store");
            var mismatch = call("POST", "/tickets/lookup", Map.of("code", code, field, "wrong"), null);
            assertThat(mismatch.status()).isEqualTo(404);
            assertThat(mismatch.body().get("code").asText()).isEqualTo("TICKET_NOT_FOUND");
            assertThat(mismatch.body().has("fullName")).isFalse();
        }
        assertThat(call("POST", "/tickets/lookup", Map.of("code", "made-up",
            "email", "person@example.test"), null).status()).isEqualTo(404);
    }

    @Test
    void authenticatesAndRejectsMissingAlteredAndExpiredTokens() throws Exception {
        assertThat(call("GET", "/staff/events", null, null).status()).isEqualTo(401);
        assertThat(call("GET", "/staff/auth/me", null, null).status()).isEqualTo(401);
        assertThat(call("GET", "/staff/events/" + meetup + "/attendees", null, null).status()).isEqualTo(401);
        assertThat(call("POST", "/staff/events/" + meetup + "/check-ins",
            Map.of("code", "unknown"), null).status()).isEqualTo(401);
        assertThat(call("POST", "/staff/auth/login",
            Map.of("username", "demo-staff", "password", "wrong"), null).status()).isEqualTo(401);
        String token = login();
        assertThat(call("GET", "/staff/auth/me", null, token).body().get("username").asText()).isEqualTo("demo-staff");
        assertThat(call("GET", "/staff/events", null, token + ".broken").status()).isEqualTo(401);
        assertThat(db.queryForObject("select password_hash from staff_users", String.class)).startsWith("$2");
        time.set(EVENT_DAY.plus(Duration.ofMinutes(31)));
        assertThat(call("GET", "/staff/events", null, token).status()).isEqualTo(401);
    }

    @Test
    void protectsDatabaseInvariantsEvenForDirectWrites() throws Exception {
        String code = register(meetup, "unique@example.test").body().get("code").asText();
        String insert = """
            insert into registrations (event_id, full_name, email, mobile, ticket_code, status, registered_at)
            values (?, 'Synthetic attendee', ?, ?, ?, ?, now())
            """;
        var codes = new TicketCodes();
        assertThatThrownBy(() -> db.update(insert, meetup, "other@example.test",
            "09171234567", code, "CONFIRMED")).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> db.update(insert, meetup, "unique@example.test",
            "09171234567", codes.generate(), "CONFIRMED")).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> db.update(insert, meetup, "other@example.test",
            "0917123456", codes.generate(), "CONFIRMED")).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> db.update(insert, meetup, "other@example.test",
            "09171234567", codes.generate(), "CHECKED_IN")).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> db.update("update events set ends_at = starts_at where id = ?", meetup))
            .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> db.update("update events set capacity = 0 where id = ?", meetup))
            .isInstanceOf(DataIntegrityViolationException.class);

        long other = db.queryForObject("""
            insert into events (title, description, venue, starts_at, ends_at, capacity, status)
            select 'Second available event', description, venue, starts_at, ends_at, capacity, status
            from events where id = ?
            returning id
            """, Long.class, meetup);
        try {
            assertThat(register(other, "unique@example.test").status()).isEqualTo(201);
        } finally {
            db.update("delete from registrations where event_id = ?", other);
            db.update("delete from events where id = ?", other);
        }
    }

    @Test
    void checksEventDayAndPreservesOriginalAdmissionAndCounts() throws Exception {
        String code = register(meetup, "person@example.test").body().get("code").asText();
        time.set(EVENT_DAY.minusSeconds(2));
        assertThat(scan(meetup, code, login()).get("outcome").asText()).isEqualTo("WRONG_DAY");
        time.set(EVENT_DAY);
        String token = login();
        assertThat(scan(workshop, code, token).get("outcome").asText()).isEqualTo("INVALID_TICKET");
        assertThat(scan(meetup, "CDM-000001", token).get("outcome").asText()).isEqualTo("INVALID_TICKET");
        JsonNode first = scan(meetup, code, token);
        assertThat(first.get("outcome").asText()).isEqualTo("CHECKED_IN");
        assertThat(first.get("attendeeName").asText()).isEqualTo("Test Attendee");
        time.set(EVENT_DAY.plusSeconds(5));
        JsonNode second = scan(meetup, code, token);
        assertThat(second.get("outcome").asText()).isEqualTo("ALREADY_CHECKED_IN");
        assertThat(second.get("checkedInAt")).isEqualTo(first.get("checkedInAt"));
        assertThat(db.queryForObject("select checked_in_by from registrations where ticket_code = ?", Long.class, code))
            .isNotNull();

        String list = "/staff/events/" + meetup + "/attendees";
        for (String query : new String[] {"test", code}) {
            var rows = call("GET", list + "?q=" + query, null, token).body();
            assertThat(rows.get("attendees").size()).isEqualTo(1);
            assertThat(rows.get("registered").asInt()).isEqualTo(1);
            assertThat(rows.get("checkedIn").asInt()).isEqualTo(1);
        }
        var none = call("GET", list + "?q=absent", null, token).body();
        assertThat(none.get("attendees").size()).isZero();
        assertThat(none.get("registered").asInt()).isEqualTo(1);
    }

    @Test
    void onlyOneConcurrentCallerGetsTheLastSpot() throws Exception {
        var codes = new TicketCodes();
        for (int index = 0; index < 29; index++) {
            db.update("""
                insert into registrations
                    (event_id, full_name, email, mobile, ticket_code, status, registered_at)
                values (?, 'Synthetic attendee', ?, '09171234567', ?, 'CONFIRMED', ?)
                """, meetup, "seat" + index + "@example.test", codes.generate(),
                OffsetDateTime.ofInstant(EVENT_DAY, ZoneOffset.UTC));
        }
        var start = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> first = () -> { start.await(5, TimeUnit.SECONDS); return register(meetup, "one@example.test").status(); };
            Callable<Integer> second = () -> { start.await(5, TimeUnit.SECONDS); return register(meetup, "two@example.test").status(); };
            var results = pool.invokeAll(java.util.List.of(first, second));
            assertThat(java.util.List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(201, 409);
            assertThat(db.queryForObject("select count(*) from registrations where event_id = ?", Integer.class, meetup))
                .isEqualTo(30);
        } finally {
            pool.shutdownNow();
        }
    }

    private String login() throws Exception {
        var response = call("POST", "/staff/auth/login",
            Map.of("username", "demo-staff", "password", "local-test-password"), null);
        assertThat(response.status()).isEqualTo(200);
        return response.body().get("token").asText();
    }

    private Response register(long event, String email) throws Exception {
        return call("POST", "/events/" + event + "/registrations",
            Map.of("fullName", "Test Attendee", "email", email, "mobile", "09171234567"), null);
    }

    private JsonNode scan(long event, String code, String token) throws Exception {
        return call("POST", "/staff/events/" + event + "/check-ins", Map.of("code", code), token).body();
    }

    private Response call(String method, String path, Object body, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api" + path))
            .timeout(Duration.ofSeconds(10));
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        }
        var response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        return new Response(response.statusCode(), json.readTree(response.body()),
            response.headers().firstValue("Cache-Control").orElse(""));
    }

    private record Response(int status, JsonNode body, String cacheControl) {}

    @TestConfiguration
    static class FixedClockConfig {
        @Bean AtomicReference<Instant> testTime() { return new AtomicReference<>(EVENT_DAY); }

        @Bean @Primary Clock testClock(AtomicReference<Instant> testTime) {
            return new Clock() {
                @Override public ZoneId getZone() { return MANILA; }
                @Override public Clock withZone(ZoneId zone) { return Clock.fixed(instant(), zone); }
                @Override public Instant instant() { return testTime.get(); }
            };
        }
    }
}
