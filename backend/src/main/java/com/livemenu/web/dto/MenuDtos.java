package com.livemenu.web.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public final class MenuDtos {

    public record RestaurantProfileResponse(
            UUID id,
            String slug,
            String publicUrl,
            String name,
            String logoUrl,
            String address,
            String phone,
            String openingHours,
            String timezone,
            LocalTime dayResetTime
    ) {}

    public record UpdateRestaurantRequest(
            @NotBlank @Size(max = 150) String name,
            @Size(max = 500) String address,
            @Size(max = 30) String phone,
            @Size(max = 255) String openingHours,
            @NotBlank @Size(max = 64) String timezone,
            @NotNull LocalTime dayResetTime
    ) {}

    public record CategoryRequest(
            @NotBlank @Size(max = 100) String name
    ) {}

    public record ReorderCategoriesRequest(
            @NotEmpty List<UUID> orderedIds
    ) {}

    public record CategoryResponse(
            UUID id,
            String name,
            int displayOrder
    ) {}

    public record ItemRequest(
            @NotNull UUID categoryId,
            @NotBlank @Size(max = 150) String name,
            @Size(max = 2000) String description,
            @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal priceInr,
            boolean veg
    ) {}

    public record ReorderItemsRequest(
            @NotNull UUID categoryId,
            @NotEmpty List<UUID> orderedIds
    ) {}

    public record OwnerItemResponse(
            UUID id,
            UUID categoryId,
            String name,
            String description,
            BigDecimal priceInr,
            boolean veg,
            String photoUrl,
            int displayOrder,
            LocalDate unavailableOn,
            boolean droppedToday
    ) {}

    public record OwnerItemsOverviewResponse(
            LocalDate businessDate,
            LocalTime dayResetTime,
            String timezone,
            List<CategoryResponse> categories,
            List<OwnerItemResponse> items
    ) {}

    public record PublicRestaurantInfo(
            String slug,
            String name,
            String logoUrl,
            String address,
            String phone,
            String openingHours,
            String timezone,
            LocalTime dayResetTime
    ) {}

    public record PublicItemResponse(
            UUID id,
            UUID categoryId,
            String name,
            String description,
            BigDecimal priceInr,
            boolean veg,
            String photoUrl,
            int displayOrder
    ) {}

    public record PublicMenuResponse(
            PublicRestaurantInfo restaurant,
            LocalDate businessDate,
            Instant nextResetAt,
            List<CategoryResponse> categories,
            List<PublicItemResponse> items
    ) {}
}
