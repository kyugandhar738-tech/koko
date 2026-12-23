package com.livemenu.repository;

import com.livemenu.domain.Owner;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface OwnerRepository extends JpaRepository<Owner, UUID> {
    Optional<Owner> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
}
