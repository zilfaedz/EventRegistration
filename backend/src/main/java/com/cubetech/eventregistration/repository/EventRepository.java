package com.cubetech.eventregistration.repository;

import com.cubetech.eventregistration.entity.Event;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface EventRepository extends JpaRepository<Event, Long> {
    List<Event> findByStatusAndEndsAtAfterOrderByStartsAtAsc(String status, Instant time);
    List<Event> findAllByOrderByStartsAtDesc();
    List<Event> findByStatusNotAndEndsAtAfterOrderByStartsAtAsc(String status, Instant time);
    List<Event> findByStatusNotOrderByStartsAtDesc(String status);
    Optional<Event> findByDemoKey(String demoKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Event e where e.id = :id")
    Optional<Event> findForUpdate(@Param("id") long id);
}
