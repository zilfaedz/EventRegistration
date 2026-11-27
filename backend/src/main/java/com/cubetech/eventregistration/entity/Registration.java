package com.cubetech.eventregistration.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "registrations")
public class Registration {
    public enum Status { CONFIRMED, CHECKED_IN, WAITLISTED, CANCELLED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id")
    private Event event;

    private String fullName;
    private String email;
    private String mobile;
    private String ticketCode;

    @Enumerated(EnumType.STRING)
    private Status status;

    private Instant registeredAt;
    private Instant checkedInAt;
    private Instant waitlistJoinedAt;
    private Instant cancelledAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "checked_in_by")
    private StaffUser checkedInBy;

    protected Registration() {}

    public Registration(Event event, String fullName, String email, String mobile,
                        String ticketCode, Instant registeredAt) {
        this(event, fullName, email, mobile, ticketCode, registeredAt, false);
    }

    public Registration(Event event, String fullName, String email, String mobile,
                        String ticketCode, Instant registeredAt, boolean waitlisted) {
        this.event = event;
        this.fullName = fullName;
        this.email = email;
        this.mobile = mobile;
        this.ticketCode = ticketCode;
        this.registeredAt = registeredAt;
        this.status = waitlisted ? Status.WAITLISTED : Status.CONFIRMED;
        this.waitlistJoinedAt = waitlisted ? registeredAt : null;
    }

    public void cancel(Instant at) {
        status = Status.CANCELLED;
        cancelledAt = at;
    }

    public void promote() { status = Status.CONFIRMED; }

    public void undoCheckIn() {
        status = Status.CONFIRMED;
        checkedInAt = null;
        checkedInBy = null;
    }

    public Long getId() { return id; }
    public void checkIn(StaffUser staff, Instant at) {
        if (status != Status.CONFIRMED) {
            throw new IllegalStateException("Only a confirmed registration can be checked in");
        }
        status = Status.CHECKED_IN;
        checkedInBy = staff;
        checkedInAt = at;
    }

    public Event getEvent() { return event; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getMobile() { return mobile; }
    public String getTicketCode() { return ticketCode; }
    public Status getStatus() { return status; }
    public Instant getRegisteredAt() { return registeredAt; }
    public Instant getCheckedInAt() { return checkedInAt; }
    public StaffUser getCheckedInBy() { return checkedInBy; }
}
