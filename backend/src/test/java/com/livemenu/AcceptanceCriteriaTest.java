package com.livemenu;

import com.livemenu.domain.Category;
import com.livemenu.domain.Item;
import com.livemenu.domain.Owner;
import com.livemenu.domain.Restaurant;
import com.livemenu.repository.CategoryRepository;
import com.livemenu.repository.ItemRepository;
import com.livemenu.repository.OwnerRepository;
import com.livemenu.repository.RestaurantRepository;
import com.livemenu.service.BusinessDayService;
import com.livemenu.service.MenuEventService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AcceptanceCriteriaTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OwnerRepository ownerRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private BusinessDayService businessDayService;

    @Autowired
    private MenuEventService menuEventService;

    @Test
    void itemDroppedYesterday_returnsAutomaticallyTodayWithoutCron() throws Exception {
        UUID ownerId = UUID.randomUUID();
        ownerRepository.save(new Owner(ownerId, "reset-qa@example.com", "$2a$10$dummyhashfortestonly123456789012"));

        UUID restaurantId = UUID.randomUUID();
        Restaurant restaurant = new Restaurant(restaurantId, ownerId, "reset-qa-cafe", "Reset QA Cafe");
        restaurantRepository.save(restaurant);

        UUID catId = UUID.randomUUID();
        categoryRepository.save(new Category(catId, restaurantId, "Beverages", 0));

        LocalDate today = businessDayService.currentBusinessDate(restaurant);
        Item droppedYesterday = new Item(
                UUID.randomUUID(), restaurantId, catId,
                "Masala Chai", "Spiced tea", new BigDecimal("40.00"), true, 0
        );
        droppedYesterday.setUnavailableOn(today.minusDays(1));
        itemRepository.save(droppedYesterday);

        Item droppedToday = new Item(
                UUID.randomUUID(), restaurantId, catId,
                "Filter Coffee", "South Indian coffee", new BigDecimal("50.00"), true, 1
        );
        droppedToday.setUnavailableOn(today);
        itemRepository.save(droppedToday);

        mockMvc.perform(get("/api/public/menus/reset-qa-cafe"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Masala Chai"));
    }

    @Test
    void menuEventService_subscribesAndPublishesWithoutErrors() {
        UUID restaurantId = UUID.randomUUID();
        SseEmitter emitter = menuEventService.subscribe(restaurantId);
        assertThat(emitter).isNotNull();
        menuEventService.publishMenuUpdated(restaurantId);
        emitter.complete();
    }
}
