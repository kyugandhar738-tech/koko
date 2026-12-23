package com.livemenu.service;

import com.livemenu.domain.Category;
import com.livemenu.domain.Item;
import com.livemenu.domain.Restaurant;
import com.livemenu.repository.CategoryRepository;
import com.livemenu.repository.ItemRepository;
import com.livemenu.repository.RestaurantRepository;
import com.livemenu.security.OwnerPrincipal;
import com.livemenu.service.MenuEventService.MenuUpdatedEvent;
import com.livemenu.web.ApiException;
import com.livemenu.web.dto.MenuDtos.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.zone.ZoneRulesException;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OwnerMenuService {

    private final RestaurantRepository restaurantRepository;
    private final CategoryRepository categoryRepository;
    private final ItemRepository itemRepository;
    private final BusinessDayService businessDayService;
    private final ImageStorageService imageStorageService;
    private final QrCodeService qrCodeService;
    private final ApplicationEventPublisher eventPublisher;

    public OwnerMenuService(RestaurantRepository restaurantRepository,
                            CategoryRepository categoryRepository,
                            ItemRepository itemRepository,
                            BusinessDayService businessDayService,
                            ImageStorageService imageStorageService,
                            QrCodeService qrCodeService,
                            ApplicationEventPublisher eventPublisher) {
        this.restaurantRepository = restaurantRepository;
        this.categoryRepository = categoryRepository;
        this.itemRepository = itemRepository;
        this.businessDayService = businessDayService;
        this.imageStorageService = imageStorageService;
        this.qrCodeService = qrCodeService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public RestaurantProfileResponse getRestaurant(OwnerPrincipal principal) {
        return toProfileResponse(requireRestaurant(principal));
    }

    @Transactional
    public RestaurantProfileResponse updateRestaurant(OwnerPrincipal principal, UpdateRestaurantRequest req) {
        try {
            ZoneId.of(req.timezone().trim());
        } catch (ZoneRulesException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid timezone: " + req.timezone());
        }

        Restaurant restaurant = requireRestaurant(principal);
        restaurant.setName(req.name().trim());
        restaurant.setAddress(trimToNull(req.address()));
        restaurant.setPhone(trimToNull(req.phone()));
        restaurant.setOpeningHours(trimToNull(req.openingHours()));
        restaurant.setTimezone(req.timezone().trim());
        restaurant.setDayResetTime(req.dayResetTime());
        restaurantRepository.save(restaurant);

        eventPublisher.publishEvent(new MenuUpdatedEvent(restaurant.getId()));
        return toProfileResponse(restaurant);
    }

    @Transactional
    public RestaurantProfileResponse updateLogo(OwnerPrincipal principal, MultipartFile file) {
        Restaurant restaurant = requireRestaurant(principal);
        String url = imageStorageService.store(file);
        restaurant.setLogoUrl(url);
        restaurantRepository.save(restaurant);
        eventPublisher.publishEvent(new MenuUpdatedEvent(restaurant.getId()));
        return toProfileResponse(restaurant);
    }

    @Transactional(readOnly = true)
    public QrDownload getQrPng(OwnerPrincipal principal) {
        Restaurant restaurant = requireRestaurant(principal);
        byte[] png = qrCodeService.generateQrPng(restaurant.getSlug());
        return new QrDownload(restaurant.getSlug(), png);
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories(OwnerPrincipal principal) {
        return categoryRepository.findByRestaurantIdOrderByDisplayOrderAscCreatedAtAsc(principal.restaurantId())
                .stream()
                .map(this::toCategoryResponse)
                .toList();
    }

    @Transactional
    public CategoryResponse createCategory(OwnerPrincipal principal, CategoryRequest req) {
        UUID restaurantId = principal.restaurantId();
        int nextOrder = categoryRepository.countByRestaurantId(restaurantId);
        Category category = new Category(UUID.randomUUID(), restaurantId, req.name().trim(), nextOrder);
        categoryRepository.save(category);
        eventPublisher.publishEvent(new MenuUpdatedEvent(restaurantId));
        return toCategoryResponse(category);
    }

    @Transactional
    public CategoryResponse renameCategory(OwnerPrincipal principal, UUID categoryId, CategoryRequest req) {
        Category category = categoryRepository.findByIdAndRestaurantId(categoryId, principal.restaurantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Category not found"));
        category.setName(req.name().trim());
        categoryRepository.save(category);
        eventPublisher.publishEvent(new MenuUpdatedEvent(principal.restaurantId()));
        return toCategoryResponse(category);
    }

    @Transactional
    public List<CategoryResponse> reorderCategories(OwnerPrincipal principal, ReorderCategoriesRequest req) {
        UUID restaurantId = principal.restaurantId();
        List<Category> existing = categoryRepository.findByRestaurantIdOrderByDisplayOrderAscCreatedAtAsc(restaurantId);
        Map<UUID, Category> byId = existing.stream().collect(Collectors.toMap(Category::getId, Function.identity()));

        if (req.orderedIds().size() != existing.size() || !byId.keySet().containsAll(req.orderedIds())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "orderedIds must contain all restaurant categories");
        }
        for (int i = 0; i < req.orderedIds().size(); i++) {
            byId.get(req.orderedIds().get(i)).setDisplayOrder(i);
        }
        categoryRepository.saveAll(existing);
        eventPublisher.publishEvent(new MenuUpdatedEvent(restaurantId));
        return listCategories(principal);
    }

    @Transactional
    public void deleteCategory(OwnerPrincipal principal, UUID categoryId) {
        Category category = categoryRepository.findByIdAndRestaurantId(categoryId, principal.restaurantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Category not found"));
        categoryRepository.delete(category);
        eventPublisher.publishEvent(new MenuUpdatedEvent(principal.restaurantId()));
    }

    @Transactional(readOnly = true)
    public OwnerItemsOverviewResponse listItems(OwnerPrincipal principal) {
        Restaurant restaurant = requireRestaurant(principal);
        LocalDate businessDate = businessDayService.currentBusinessDate(restaurant);
        List<CategoryResponse> categories = listCategories(principal);
        List<OwnerItemResponse> items = itemRepository
                .findByRestaurantIdOrderByDisplayOrderAscCreatedAtAsc(restaurant.getId())
                .stream()
                .map(item -> toOwnerItemResponse(item, businessDate))
                .toList();
        return new OwnerItemsOverviewResponse(
                businessDate,
                restaurant.getDayResetTime(),
                restaurant.getTimezone(),
                categories,
                items
        );
    }

    @Transactional
    public OwnerItemResponse createItem(OwnerPrincipal principal, ItemRequest req) {
        Restaurant restaurant = requireRestaurant(principal);
        Category category = categoryRepository.findByIdAndRestaurantId(req.categoryId(), restaurant.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Category not found"));

        int nextOrder = itemRepository.countByRestaurantIdAndCategoryId(restaurant.getId(), category.getId());
        Item item = new Item(
                UUID.randomUUID(),
                restaurant.getId(),
                category.getId(),
                req.name().trim(),
                trimToNull(req.description()),
                req.priceInr(),
                req.veg(),
                nextOrder
        );
        itemRepository.save(item);
        eventPublisher.publishEvent(new MenuUpdatedEvent(restaurant.getId()));
        return toOwnerItemResponse(item, businessDayService.currentBusinessDate(restaurant));
    }

    @Transactional
    public OwnerItemResponse updateItem(OwnerPrincipal principal, UUID itemId, ItemRequest req) {
        Restaurant restaurant = requireRestaurant(principal);
        Item item = itemRepository.findByIdAndRestaurantId(itemId, restaurant.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Item not found"));
        categoryRepository.findByIdAndRestaurantId(req.categoryId(), restaurant.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Category not found"));

        item.setCategoryId(req.categoryId());
        item.setName(req.name().trim());
        item.setDescription(trimToNull(req.description()));
        item.setPriceInr(req.priceInr());
        item.setVeg(req.veg());
        itemRepository.save(item);

        eventPublisher.publishEvent(new MenuUpdatedEvent(restaurant.getId()));
        return toOwnerItemResponse(item, businessDayService.currentBusinessDate(restaurant));
    }

    @Transactional
    public void deleteItem(OwnerPrincipal principal, UUID itemId) {
        Item item = itemRepository.findByIdAndRestaurantId(itemId, principal.restaurantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Item not found"));
        itemRepository.delete(item);
        eventPublisher.publishEvent(new MenuUpdatedEvent(principal.restaurantId()));
    }

    @Transactional
    public List<OwnerItemResponse> reorderItems(OwnerPrincipal principal, ReorderItemsRequest req) {
        Restaurant restaurant = requireRestaurant(principal);
        categoryRepository.findByIdAndRestaurantId(req.categoryId(), restaurant.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Category not found"));

        List<Item> existing = itemRepository.findByRestaurantIdAndCategoryIdOrderByDisplayOrderAscCreatedAtAsc(
                restaurant.getId(), req.categoryId());
        Map<UUID, Item> byId = existing.stream().collect(Collectors.toMap(Item::getId, Function.identity()));

        if (req.orderedIds().size() != existing.size() || !byId.keySet().containsAll(req.orderedIds())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "orderedIds must contain all items in the category");
        }
        for (int i = 0; i < req.orderedIds().size(); i++) {
            byId.get(req.orderedIds().get(i)).setDisplayOrder(i);
        }
        itemRepository.saveAll(existing);
        eventPublisher.publishEvent(new MenuUpdatedEvent(restaurant.getId()));

        LocalDate businessDate = businessDayService.currentBusinessDate(restaurant);
        return existing.stream()
                .sorted(Comparator.comparingInt(Item::getDisplayOrder))
                .map(item -> toOwnerItemResponse(item, businessDate))
                .toList();
    }

    @Transactional
    public OwnerItemResponse updateItemPhoto(OwnerPrincipal principal, UUID itemId, MultipartFile file) {
        Restaurant restaurant = requireRestaurant(principal);
        Item item = itemRepository.findByIdAndRestaurantId(itemId, restaurant.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Item not found"));
        String url = imageStorageService.store(file);
        item.setPhotoUrl(url);
        itemRepository.save(item);
        eventPublisher.publishEvent(new MenuUpdatedEvent(restaurant.getId()));
        return toOwnerItemResponse(item, businessDayService.currentBusinessDate(restaurant));
    }

    @Transactional
    public OwnerItemResponse dropItemForToday(OwnerPrincipal principal, UUID itemId) {
        Restaurant restaurant = requireRestaurant(principal);
        Item item = itemRepository.findByIdAndRestaurantId(itemId, restaurant.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Item not found"));
        LocalDate businessDate = businessDayService.currentBusinessDate(restaurant);
        item.setUnavailableOn(businessDate);
        itemRepository.save(item);
        eventPublisher.publishEvent(new MenuUpdatedEvent(restaurant.getId()));
        return toOwnerItemResponse(item, businessDate);
    }

    @Transactional
    public OwnerItemResponse restoreItem(OwnerPrincipal principal, UUID itemId) {
        Restaurant restaurant = requireRestaurant(principal);
        Item item = itemRepository.findByIdAndRestaurantId(itemId, restaurant.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Item not found"));
        item.setUnavailableOn(null);
        itemRepository.save(item);
        eventPublisher.publishEvent(new MenuUpdatedEvent(restaurant.getId()));
        return toOwnerItemResponse(item, businessDayService.currentBusinessDate(restaurant));
    }

    private Restaurant requireRestaurant(OwnerPrincipal principal) {
        return restaurantRepository.findById(principal.restaurantId())
                .filter(r -> r.getOwnerId().equals(principal.ownerId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Restaurant not found"));
    }

    private RestaurantProfileResponse toProfileResponse(Restaurant r) {
        return new RestaurantProfileResponse(
                r.getId(),
                r.getSlug(),
                qrCodeService.publicMenuUrl(r.getSlug()),
                r.getName(),
                r.getLogoUrl(),
                r.getAddress(),
                r.getPhone(),
                r.getOpeningHours(),
                r.getTimezone(),
                r.getDayResetTime()
        );
    }

    private CategoryResponse toCategoryResponse(Category c) {
        return new CategoryResponse(c.getId(), c.getName(), c.getDisplayOrder());
    }

    private OwnerItemResponse toOwnerItemResponse(Item item, LocalDate businessDate) {
        boolean dropped = businessDayService.isHiddenOnBusinessDate(item.getUnavailableOn(), businessDate);
        return new OwnerItemResponse(
                item.getId(),
                item.getCategoryId(),
                item.getName(),
                item.getDescription(),
                item.getPriceInr(),
                item.isVeg(),
                item.getPhotoUrl(),
                item.getDisplayOrder(),
                item.getUnavailableOn(),
                dropped
        );
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public record QrDownload(String slug, byte[] pngBytes) {}
}
