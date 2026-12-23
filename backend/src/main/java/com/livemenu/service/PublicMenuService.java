package com.livemenu.service;

import com.livemenu.domain.Restaurant;
import com.livemenu.repository.CategoryRepository;
import com.livemenu.repository.ItemRepository;
import com.livemenu.repository.RestaurantRepository;
import com.livemenu.web.ApiException;
import com.livemenu.web.dto.MenuDtos.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class PublicMenuService {

    private final RestaurantRepository restaurantRepository;
    private final CategoryRepository categoryRepository;
    private final ItemRepository itemRepository;
    private final BusinessDayService businessDayService;
    private final MenuEventService menuEventService;

    public PublicMenuService(RestaurantRepository restaurantRepository,
                             CategoryRepository categoryRepository,
                             ItemRepository itemRepository,
                             BusinessDayService businessDayService,
                             MenuEventService menuEventService) {
        this.restaurantRepository = restaurantRepository;
        this.categoryRepository = categoryRepository;
        this.itemRepository = itemRepository;
        this.businessDayService = businessDayService;
        this.menuEventService = menuEventService;
    }

    @Transactional(readOnly = true)
    public PublicMenuResponse getPublicMenu(String slug) {
        Restaurant restaurant = restaurantRepository.findBySlug(slug)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Menu not found"));

        LocalDate businessDate = businessDayService.currentBusinessDate(restaurant);
        Instant nextResetAt = businessDayService.nextResetAt(restaurant);

        List<CategoryResponse> categories = categoryRepository
                .findByRestaurantIdOrderByDisplayOrderAscCreatedAtAsc(restaurant.getId())
                .stream()
                .map(c -> new CategoryResponse(c.getId(), c.getName(), c.getDisplayOrder()))
                .toList();

        List<PublicItemResponse> items = itemRepository
                .findByRestaurantIdOrderByDisplayOrderAscCreatedAtAsc(restaurant.getId())
                .stream()
                .filter(item -> !businessDayService.isHiddenOnBusinessDate(item.getUnavailableOn(), businessDate))
                .map(item -> new PublicItemResponse(
                        item.getId(),
                        item.getCategoryId(),
                        item.getName(),
                        item.getDescription(),
                        item.getPriceInr(),
                        item.isVeg(),
                        item.getPhotoUrl(),
                        item.getDisplayOrder()
                ))
                .toList();

        PublicRestaurantInfo info = new PublicRestaurantInfo(
                restaurant.getSlug(),
                restaurant.getName(),
                restaurant.getLogoUrl(),
                restaurant.getAddress(),
                restaurant.getPhone(),
                restaurant.getOpeningHours(),
                restaurant.getTimezone(),
                restaurant.getDayResetTime()
        );

        return new PublicMenuResponse(info, businessDate, nextResetAt, categories, items);
    }

    @Transactional(readOnly = true)
    public SseEmitter subscribe(String slug) {
        Restaurant restaurant = restaurantRepository.findBySlug(slug)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Menu not found"));
        return menuEventService.subscribe(restaurant.getId());
    }
}
