package com.cubetech.eventregistration.repository;

import com.cubetech.eventregistration.entity.Registration;
import com.cubetech.eventregistration.entity.Registration.Status;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface RegistrationRepository extends JpaRepository<Registration, Long> {
    Optional<Registration> findByTicketCode(String code);
    boolean existsByEventIdAndEmailAndStatusIn(long eventId, String email, Collection<Status> statuses);
    long countByEventIdAndStatusIn(long eventId, Collection<Status> statuses);
    long countByEventIdAndStatus(long eventId, Status status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Registration r where r.event.id = :eventId and r.ticketCode = :code")
    Optional<Registration> findForUpdate(@Param("eventId") long eventId, @Param("code") String code);

    @Query("""
        select r from Registration r
        where r.event.id = :eventId
          and (:name = '' or locate(:name, lower(r.fullName)) > 0 or r.ticketCode = :code)
        order by r.registeredAt desc, r.id desc
        """)
    Page<Registration> search(long eventId, String name, String code, Pageable pageable);
}
