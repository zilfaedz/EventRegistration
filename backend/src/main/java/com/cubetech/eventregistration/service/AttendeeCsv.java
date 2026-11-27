package com.cubetech.eventregistration.service;

import com.cubetech.eventregistration.dto.ApiDtos.Attendee;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import static com.cubetech.eventregistration.EventRegistrationApplication.MANILA;

public final class AttendeeCsv {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter
        .ofPattern("uuuu-MM-dd h:mm:ss a 'PHT'", Locale.ENGLISH).withZone(MANILA);

    private AttendeeCsv() {}

    public static byte[] encode(List<Attendee> attendees) {
        StringBuilder csv = new StringBuilder("\uFEFF");
        appendRow(csv, "Name", "Email", "Mobile", "Ticket code", "Registered at", "Status");
        for (Attendee attendee : attendees) {
            String status = switch (attendee.status()) {
                case "CHECKED_IN" -> "Checked in";
                case "WAITLISTED" -> "Waitlisted";
                case "CANCELLED" -> "Cancelled";
                default -> "Confirmed";
            };
            // Force spreadsheet text to preserve the leading zero of Philippine mobile numbers.
            appendRow(csv, attendee.fullName(), attendee.email(), "'" + attendee.mobile(),
                attendee.ticketCode(), DATE_TIME.format(attendee.registeredAt()), status);
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void appendRow(StringBuilder csv, String... values) {
        for (int index = 0; index < values.length; index++) {
            if (index > 0) csv.append(',');
            String value = values[index];
            String first = value.stripLeading();
            if (value.startsWith("\t") || value.startsWith("\r") || value.startsWith("\n")
                || (!first.isEmpty() && "=+-@＝＋－＠".indexOf(first.charAt(0)) >= 0)) {
                value = "'" + value;
            }
            csv.append('"').append(value.replace("\"", "\"\"")).append('"');
        }
        csv.append("\r\n");
    }
}
