package com.cubetech.eventregistration.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "events")
public class Event {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String title;
    private String description;
    private String venue;
    private Instant startsAt;
    private Instant endsAt;
    private int capacity;
    private String status;
    private String demoKey;

    protected Event() {}

    public Event(String title, String description, String venue, Instant startsAt,
                 Instant endsAt, int capacity, String demoKey) {
        this.title = title;
        this.description = description;
        this.venue = venue;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.capacity = capacity;
        this.status = "PUBLISHED";
        this.demoKey = demoKey;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getVenue() { return venue; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public int getCapacity() { return capacity; }
    public String getStatus() { return status; }
}
