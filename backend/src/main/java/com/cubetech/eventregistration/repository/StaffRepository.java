package com.cubetech.eventregistration.repository;

import com.cubetech.eventregistration.entity.StaffUser;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StaffRepository extends JpaRepository<StaffUser, Long> {
    Optional<StaffUser> findByUsername(String username);
}
