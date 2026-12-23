package com.livemenu.repository;

import com.livemenu.domain.Item;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ItemRepository extends JpaRepository<Item, UUID> {
    List<Item> findByRestaurantIdOrderByDisplayOrderAscCreatedAtAsc(UUID restaurantId);
    List<Item> findByRestaurantIdAndCategoryIdOrderByDisplayOrderAscCreatedAtAsc(UUID restaurantId, UUID categoryId);
    Optional<Item> findByIdAndRestaurantId(UUID id, UUID restaurantId);
    int countByRestaurantIdAndCategoryId(UUID restaurantId, UUID categoryId);
}
