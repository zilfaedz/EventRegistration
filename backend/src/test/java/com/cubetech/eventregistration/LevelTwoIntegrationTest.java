package com.cubetech.eventregistration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static com.cubetech.eventregistration.EventRegistrationApplication.MANILA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

@SpringBootTest(properties = {
    "app.jwt-secret=JnNcT9RPOh2APGS8KlWnndRDkfABLvjNrNb3DZkD70s=",
    "app.demo.enabled=true", "app.demo.username=demo-staff",
    "app.demo.password=local-test-password", "app.demo.date=2030-06-10",
    "spring.flyway.default-schema=level_two", "spring.jpa.properties.hibernate.default_schema=level_two"
})
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "RUN_POSTGRES_TESTS", matches = "true")
class LevelTwoIntegrationTest {
    private static final Instant BEFORE_START = Instant.parse("2030-06-09T23:00:00Z");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate db;
    @Autowired DataSource dataSource;
    @Autowired AtomicReference<Instant> time;

    private String token;

    @DynamicPropertySource
    static void testDatabase(DynamicPropertyRegistry properties) {
        String url = System.getenv().getOrDefault("TEST_DATABASE_URL",
            "jdbc:postgresql://127.0.0.1:5432/event_registration_test");
        if (!url.matches("jdbc:postgresql://(?:127\\.0\\.0\\.1|localhost):[0-9]+/event_registration_test")) {
            throw new IllegalArgumentException("Use a dedicated local event_registration_test database.");
        }
        properties.add("spring.datasource.url", () -> url + "?currentSchema=level_two");
    }

    @BeforeEach
    void signIn() throws Exception {
        time.set(BEFORE_START);
        token = login().get("token").asText();
    }

    @Test
    void enforcesEventLifecycleAndScheduleAndCapacityValidation() throws Exception {
        assertThat(call("GET", "/staff/dashboard", null, null).status()).isEqualTo(401);
        assertThat(call("POST", "/staff/events", event(3), null).status()).isEqualTo(401);
        var reversed = new java.util.HashMap<>(event(3));
        reversed.put("endTime", "07:59");
        assertThat(staff("POST", "/events", reversed, 400).get("fieldErrors").has("endTime")).isTrue();
        reversed.put("endTime", "08:00");
        assertThat(staff("POST", "/events", reversed, 400).get("code").asText()).isEqualTo("INVALID_EVENT_TIME");
        assertThat(staff("POST", "/events", event(0), 400).get("fieldErrors").has("capacity")).isTrue();
        var fractional = new java.util.HashMap<>(event(3));
        fractional.put("capacity", 2.5);
        staff("POST", "/events", fractional, 400);
        fractional.put("capacity", 2);
        fractional.put("date", "2030-02-30");
        staff("POST", "/events", fractional, 400);

        var input = event(3);
        JsonNode created = staff("POST", "/events", input, 201);
        long id = created.get("id").asLong();
        String route = "/events/" + id;
        assertThat(created.get("status").asText()).isEqualTo("DRAFT");
        assertThat(call("GET", route, null, null).status()).isEqualTo(404);
        assertThat(register(id, "Draft test", email(), false).status()).isEqualTo(404);
        assertThat(staff("POST", route + "/close", null, 409).get("code").asText())
            .isEqualTo("EVENT_CANNOT_CLOSE");
        staff("POST", route + "/publish", null, 200);
        assertThat(call("GET", route, null, null).status()).isEqualTo(200);
        assertThat(findEvent(call("GET", "/events", null, null).body(), id).get("title").asText())
            .isEqualTo(input.get("title"));
        assertThat(register(id, "A", email(), false).status()).isEqualTo(201);
        assertThat(register(id, "B", email(), false).status()).isEqualTo(201);
        assertThat(staff("PUT", route, event(1), 409).get("code").asText()).isEqualTo("CAPACITY_BELOW_OCCUPANCY");
        JsonNode edited = staff("PUT", route, event(2), 200);
        assertThat(edited.get("capacity").asInt()).isEqualTo(2);
        assertThat(edited.get("startsAt").asText()).isEqualTo("2030-06-10T00:00:00Z");
        assertThat(staff("POST", route + "/close", null, 200).get("status").asText()).isEqualTo("CLOSED");
        assertThat(call("GET", route, null, null).status()).isEqualTo(404);
        assertThat(register(id, "Closed test", email(), true).status()).isEqualTo(404);
        assertThat(staff("POST", route + "/waitlist/promote-next", null, 409).get("code").asText())
            .isEqualTo("PROMOTION_UNAVAILABLE");
        staff("POST", route + "/publish", null, 409);
    }

    @Test
    void promotesFifoAndProtectsAttendeeAndStaffCancellation() throws Exception {
        long id = publish(1);
        String route = "/events/" + id;
        String firstEmail = email();
        String ownerEmail = email();
        String owner = code(register(id, "Owner", ownerEmail, false));
        String first = code(register(id, "First waiting", firstEmail, true));
        String secondEmail = email();
        String second = code(register(id, "Second waiting", secondEmail, true));
        String third = code(register(id, "Third waiting", email(), true));
        assertThat(lookup(first, firstEmail).get("waitlistPosition").asInt()).isEqualTo(1);
        assertThat(lookup(second, secondEmail).get("waitlistPosition").asInt()).isEqualTo(2);
        assertThat(scan(id, first).get("outcome").asText()).isEqualTo("WAITLISTED");
        assertThat(register(id, "Duplicate", firstEmail.toUpperCase(java.util.Locale.ROOT), true).status()).isEqualTo(409);
        assertThat(cancelOwn(owner, email()).status()).isEqualTo(404);
        assertThat(call("POST", "/tickets/cancel", Map.of("code", owner, "mobile", "09171234567"), null).status())
            .isEqualTo(400);
        String ownerRoute = "/registrations/" + rowId(owner);
        staff("POST", route + "/waitlist/promote-next", null, 409);
        assertThat(cancelOwn(owner, ownerEmail).body().get("status").asText()).isEqualTo("CANCELLED");
        assertThat(cancelOwn(owner, ownerEmail).status()).isEqualTo(200);
        assertThat(call("GET", route, null, null).body().get("spotsLeft").asInt()).isEqualTo(1);
        assertThat(scan(id, owner).get("outcome").asText()).isEqualTo("CANCELLED");
        assertThat(register(id, "Queue bypass", email(), false).body().get("code").asText()).isEqualTo("WAITLIST_ACTIVE");
        assertThat(code(register(id, "Owner returns", ownerEmail, true))).isNotEqualTo(owner);

        assertThat(staff("POST", route + "/registrations/" + rowId(third) + "/cancel", null, 200)
            .get("status").asText()).isEqualTo("CANCELLED");
        assertThat(staff("POST", route + "/waitlist/promote-next", null, 200).get("ticketCode").asText()).isEqualTo(first);
        assertThat(lookup(first, firstEmail).get("status").asText()).isEqualTo("CONFIRMED");
        assertThat(lookup(second, secondEmail).get("waitlistPosition").asInt()).isEqualTo(1);
        assertThat(scan(id, first).get("outcome").asText()).isEqualTo("CHECKED_IN");
        assertThat(cancelOwn(first, firstEmail).body().get("code").asText()).isEqualTo("CANNOT_CANCEL_CHECKED_IN");
        assertThat(staff("POST", route + "/registrations/" + rowId(first) + "/cancel", null, 409)
            .get("code").asText()).isEqualTo("CANNOT_CANCEL_CHECKED_IN");

        long another = publish(1);
        staff("POST", "/events/" + another + ownerRoute + "/cancel", null, 404);
        staff("POST", "/events/" + another + "/waitlist/promote-next", null, 409);
    }

    @Test
    void returnsLiveCountsAndRecordsUndoIdentityTimeAndPriorCheckIn() throws Exception {
        long id = publish(4);
        String route = "/events/" + id;
        String code = code(register(id, "Door guest", email(), false));
        long row = rowId(code);
        String undoPath = route + "/registrations/" + row + "/undo-check-in";
        assertThat(staff("GET", route + "/check-in-stats", null, 200).get("checkedIn").asInt()).isZero();
        var checked = scan(id, code);
        assertThat(checked.get("stats").get("checkedIn").asInt()).isEqualTo(1);
        Instant firstCheckIn = Instant.parse(checked.get("checkedInAt").asText());
        time.set(BEFORE_START.plusSeconds(20));
        var originalStaff = db.queryForObject("select checked_in_by from registrations where id = ?", Long.class, row);
        db.update("insert into staff_users (name, username, password_hash, role) "
            + "select 'Second staff', ?, password_hash, role from staff_users where id = ?",
            "staff-" + UUID.randomUUID(), originalStaff);
        String secondName = db.queryForObject(
            "select username from staff_users where name = 'Second staff' order by id desc limit 1", String.class);
        var authentication = call("POST", "/staff/auth/login",
            Map.of("username", secondName, "password", "local-test-password"), null).body();
        var undo = call("POST", "/staff" + undoPath, null, authentication.get("token").asText());
        assertThat(undo.status()).isEqualTo(200);
        long undoneBy = undo.body().get("undoneBy").get("id").asLong();
        assertThat(undoneBy).isNotEqualTo(originalStaff);
        assertThat(undo.body().get("undoneAt").asText()).isEqualTo(time.get().toString());
        var audit = db.queryForMap("select * from check_in_undos where registration_id = ?", row);
        assertThat(audit.get("undone_by")).isEqualTo(undoneBy);
        assertThat(audit.get("previous_checked_in_by")).isEqualTo(originalStaff);
        assertThat(((java.sql.Timestamp) audit.get("previous_checked_in_at")).toInstant()).isEqualTo(firstCheckIn);
        assertThat(((java.sql.Timestamp) audit.get("undone_at")).toInstant()).isEqualTo(time.get());
        assertThat(staff("GET", route + "/check-in-stats", null, 200).get("checkedIn").asInt()).isZero();
        staff("POST", undoPath, null, 409);
        var differentDate = new java.util.HashMap<>(event(4));
        differentDate.put("date", "2030-06-11");
        assertThat(staff("PUT", route, differentDate, 409).get("code").asText()).isEqualTo("EVENT_DAY_LOCKED");
        time.set(BEFORE_START.plusSeconds(30));
        var checkedAgain = scan(id, code);
        assertThat(checkedAgain.get("outcome").asText()).isEqualTo("CHECKED_IN");
        assertThat(Instant.parse(checkedAgain.get("checkedInAt").asText())).isAfter(firstCheckIn);
    }

    @Test
    void dashboardMatchesEventTotalsAndCsvIsAuthorizedScopedAndEscaped() throws Exception {
        long id = publish(3);
        String route = "/events/" + id;
        String confirmed = code(register(id, "José, \"Jun\"", email(), false));
        String admitted = code(register(id, "=1+1", email(), false));
        String cancelledEmail = email();
        String cancelled = code(register(id, "Withdrew", cancelledEmail, false));
        code(register(id, "Waiting", email(), true));
        assertThat(cancelOwn(cancelled, cancelledEmail).status()).isEqualTo(200);
        assertThat(scan(id, admitted).get("outcome").asText()).isEqualTo("CHECKED_IN");
        long another = publish(1);
        String other = code(register(another, "Other event attendee", email(), false));

        var before = findEvent(staff("GET", "/dashboard", null, 200), id);
        assertThat(before.get("noShows").isNull()).isTrue();
        time.set(Instant.parse("2030-06-10T00:00:00Z"));
        token = login().get("token").asText();
        var dashboard = findEvent(staff("GET", "/dashboard", null, 200), id);
        var attendeeList = staff("GET", route + "/attendees", null, 200);
        for (String field : new String[]{"capacity", "registered", "confirmed", "checkedIn", "waitlisted", "cancelled"}) {
            assertThat(dashboard.get(field)).isEqualTo(attendeeList.get(field));
        }
        assertThat(dashboard.get("capacity").asInt()).isEqualTo(3);
        for (String field : new String[]{"confirmed", "checkedIn", "waitlisted", "cancelled", "noShows"}) {
            assertThat(dashboard.get(field).asInt()).as(field).isEqualTo(1);
        }

        String export = "/staff" + route + "/attendees.csv";
        assertThat(call("GET", export, null, null).status()).isEqualTo(401);
        var result = mvc.perform(request(HttpMethod.GET, "/api" + export)
            .header("Authorization", "Bearer " + token).accept("text/csv")).andReturn().getResponse();
        assertThat(result.getStatus()).isEqualTo(200);
        assertThat(result.getHeader("Content-Disposition")).contains("event-" + id + "-attendees.csv");
        assertThat(result.getHeader("Cache-Control")).contains("no-store");
        byte[] bytes = result.getContentAsByteArray();
        assertThat(bytes).startsWith((byte) 0xef, (byte) 0xbb, (byte) 0xbf);
        assertThat(new String(bytes, java.nio.charset.StandardCharsets.UTF_8))
            .contains("\"José, \"\"Jun\"\"\"", "\"'=1+1\"", "PHT", confirmed, admitted, "Waitlisted", "Cancelled")
            .doesNotContain(other, "Other event attendee");
    }

    @Test
    void upgradesPopulatedV1SchemaWithoutLosingRowsOrConstraints() {
        String schema = "upgrade_" + UUID.randomUUID().toString().replace("-", "");
        var v1 = Flyway.configure().dataSource(dataSource).schemas(schema).defaultSchema(schema).target("1").load();
        assertThat(v1.migrate().migrationsExecuted).isEqualTo(1);
        db.update("insert into " + schema + ".events (id, title, description, venue, starts_at, ends_at, capacity, status)"
            + " values (10, 'V1 event', 'Existing description', 'Existing venue', now(), now() + interval '2 hours', 4, 'PUBLISHED')");
        db.update("insert into " + schema + ".staff_users (id, name, username, password_hash, role)"
            + " values (20, 'V1 Staff', 'old-staff', 'existing-hash', 'STAFF')");
        db.update("insert into " + schema + ".registrations "
            + "(id, event_id, full_name, email, mobile, ticket_code, status, registered_at, checked_in_at, checked_in_by)"
            + " values (30, 10, 'V1 Ticket', 'old@example.test', '09171234567', '0123456789ABCDEFGHJKMNPQRS',"
            + " 'CHECKED_IN', now(), '2030-06-10T00:00:00Z', 20)");

        var latest = Flyway.configure().dataSource(dataSource).schemas(schema).defaultSchema(schema).load();
        assertThat(latest.migrate().migrationsExecuted).isEqualTo(2);
        latest.validate();
        assertThat(db.queryForObject("select title from " + schema + ".events where id = 10", String.class))
            .isEqualTo("V1 event");
        assertThat(db.queryForObject("select password_hash from " + schema + ".staff_users where id = 20", String.class))
            .isEqualTo("existing-hash");
        var record = db.queryForMap("select * from " + schema + ".registrations where id = 30");
        assertThat(record).containsEntry("ticket_code", "0123456789ABCDEFGHJKMNPQRS")
            .containsEntry("status", "CHECKED_IN").containsEntry("checked_in_by", 20L);
        assertThat(((java.sql.Timestamp) record.get("checked_in_at")).toInstant())
            .isEqualTo(Instant.parse("2030-06-10T00:00:00Z"));
        assertThatThrownBy(() -> db.update("update " + schema + ".registrations set status = 'CANCELLED' where id = 30"))
            .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> db.update("update " + schema + ".events set status = 'ARCHIVED' where id = 10"))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    private Map<String, Object> event(int capacity) {
        return Map.of("title", "Level two " + UUID.randomUUID(), "description", "Acceptance test event",
            "venue", "Cebu City", "date", "2030-06-10", "startTime", "08:00", "endTime", "22:00", "capacity", capacity);
    }

    private long publish(int capacity) throws Exception {
        long id = staff("POST", "/events", event(capacity), 201).get("id").asLong();
        staff("POST", "/events/" + id + "/publish", null, 200);
        return id;
    }

    private JsonNode login() throws Exception {
        var response = call("POST", "/staff/auth/login",
            Map.of("username", "demo-staff", "password", "local-test-password"), null);
        assertThat(response.status()).isEqualTo(200);
        return response.body();
    }

    private JsonNode staff(String method, String route, Object data, int status) throws Exception {
        var response = call(method, "/staff" + route, data, token);
        assertThat(response.status()).as("%s %s %s", method, route, response.body()).isEqualTo(status);
        return response.body();
    }

    private Response register(long id, String name, String email, boolean waitlist) throws Exception {
        return call("POST", "/events/" + id + "/registrations",
            Map.of("fullName", name, "email", email, "mobile", "09171234567", "joinWaitlist", waitlist), null);
    }

    private Response cancelOwn(String code, String email) throws Exception {
        return call("POST", "/tickets/cancel", Map.of("code", code, "email", email), null);
    }

    private JsonNode lookup(String code, String email) throws Exception {
        var response = call("POST", "/tickets/lookup", Map.of("code", code, "email", email), null);
        assertThat(response.status()).isEqualTo(200);
        return response.body();
    }

    private JsonNode scan(long id, String code) throws Exception {
        return staff("POST", "/events/" + id + "/check-ins", Map.of("code", code), 200);
    }

    private long rowId(String code) {
        return db.queryForObject("select id from registrations where ticket_code = ?", Long.class, code);
    }

    private static String code(Response response) {
        assertThat(response.status()).as("Registration response: %s", response.body()).isEqualTo(201);
        return response.body().get("code").asText();
    }

    private static JsonNode findEvent(JsonNode events, long id) {
        return java.util.stream.StreamSupport.stream(events.spliterator(), false)
            .filter(event -> event.get("id").asLong() == id).findFirst().orElseThrow();
    }

    private static String email() { return UUID.randomUUID() + "@example.test"; }

    private Response call(String verb, String path, Object data, String jwt) throws Exception {
        var request = request(HttpMethod.valueOf(verb), "/api" + path);
        if (data != null) request.contentType("application/json").content(json.writeValueAsBytes(data));
        if (jwt != null) request.header("Authorization", "Bearer " + jwt);
        var result = mvc.perform(request).andReturn().getResponse();
        return new Response(result.getStatus(), json.readTree(result.getContentAsByteArray()));
    }

    private record Response(int status, JsonNode body) {}

    @TestConfiguration
    static class FixedClock {
        @Bean AtomicReference<Instant> levelTwoTime() { return new AtomicReference<>(BEFORE_START); }

        @Bean @Primary Clock levelTwoClock(AtomicReference<Instant> time) {
            return new Clock() {
                @Override public ZoneId getZone() { return MANILA; }
                @Override public Clock withZone(ZoneId zone) { return Clock.fixed(instant(), zone); }
                @Override public Instant instant() { return time.get(); }
            };
        }
    }
}
