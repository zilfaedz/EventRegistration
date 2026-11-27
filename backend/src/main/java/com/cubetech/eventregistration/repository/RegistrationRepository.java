package com.cubetech.eventregistration.repository;

import com.cubetech.eventregistration.entity.Registration;
import com.cubetech.eventregistration.entity.Registration.Status;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface RegistrationRepository extends JpaRepository<Registration, Long> {
    Optional<Registration> findByTicketCode(String code);
    boolean existsByEventIdAndEmailAndStatusNot(long eventId, String email, Status status);
    long countByEventIdAndStatusIn(long eventId, Collection<Status> statuses);
    long countByEventIdAndStatus(long eventId, Status status);
    long countByEventIdAndStatusAndIdLessThan(long eventId, Status status, long id);
    boolean existsByEventIdAndStatus(long eventId, Status status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Registration> findFirstByEventIdAndStatusOrderByIdAsc(long eventId, Status status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Registration> findByEventIdAndId(long eventId, long id);

    @Query("select r.event.id from Registration r where r.ticketCode = :code and r.email = :email")
    Optional<Long> eventIdForVerifiedTicket(@Param("code") String code, @Param("email") String email);

    List<Registration> findAllByEventIdOrderByRegisteredAtDescIdDesc(long eventId);

    interface StatusCount {
        long getEventId();
        Status getStatus();
        long getTotal();
    }

    @Query("""
        select r.event.id as eventId, r.status as status, count(r) as total
        from Registration r where r.event.id in :eventIds group by r.event.id, r.status
        """)
    List<StatusCount> countByEventAndStatus(@Param("eventIds") Collection<Long> eventIds);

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
