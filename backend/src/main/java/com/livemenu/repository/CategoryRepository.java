package com.livemenu.repository;

import com.livemenu.domain.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {
    List<Category> findByRestaurantIdOrderByDisplayOrderAscCreatedAtAsc(UUID restaurantId);
    Optional<Category> findByIdAndRestaurantId(UUID id, UUID restaurantId);
    int countByRestaurantId(UUID restaurantId);
}
