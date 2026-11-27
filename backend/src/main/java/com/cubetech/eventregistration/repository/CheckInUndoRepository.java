package com.cubetech.eventregistration.repository;

import com.cubetech.eventregistration.entity.CheckInUndo;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CheckInUndoRepository extends JpaRepository<CheckInUndo, Long> {
    boolean existsByRegistrationEventId(long eventId);
}
