package com.cubetech.eventregistration.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "check_in_undos")
public class CheckInUndo {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Registration registration;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "undone_by")
    private StaffUser undoneBy;

    private Instant undoneAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "previous_checked_in_by")
    private StaffUser previousCheckedInBy;

    private Instant previousCheckedInAt;

    protected CheckInUndo() {}

    public CheckInUndo(Registration registration, StaffUser actor, Instant undoneAt) {
        this.registration = registration;
        this.undoneBy = actor;
        this.undoneAt = undoneAt;
        this.previousCheckedInBy = registration.getCheckedInBy();
        this.previousCheckedInAt = registration.getCheckedInAt();
    }
}
