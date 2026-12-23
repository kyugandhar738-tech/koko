package com.livemenu.repository;

import com.livemenu.domain.Restaurant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RestaurantRepository extends JpaRepository<Restaurant, UUID> {
    Optional<Restaurant> findByOwnerId(UUID ownerId);
    Optional<Restaurant> findBySlug(String slug);
    boolean existsBySlug(String slug);
}
