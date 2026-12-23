package com.livemenu.web;

import com.livemenu.security.OwnerPrincipal;
import com.livemenu.service.OwnerMenuService;
import com.livemenu.web.dto.MenuDtos.CategoryRequest;
import com.livemenu.web.dto.MenuDtos.CategoryResponse;
import com.livemenu.web.dto.MenuDtos.ReorderCategoriesRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/categories")
public class OwnerCategoryController {

    private final OwnerMenuService ownerMenuService;

    public OwnerCategoryController(OwnerMenuService ownerMenuService) {
        this.ownerMenuService = ownerMenuService;
    }

    @GetMapping
    public ResponseEntity<List<CategoryResponse>> list(@AuthenticationPrincipal OwnerPrincipal principal) {
        return ResponseEntity.ok(ownerMenuService.listCategories(principal));
    }

    @PostMapping
    public ResponseEntity<CategoryResponse> create(@AuthenticationPrincipal OwnerPrincipal principal,
                                                   @Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ownerMenuService.createCategory(principal, request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CategoryResponse> rename(@AuthenticationPrincipal OwnerPrincipal principal,
                                                   @PathVariable UUID id,
                                                   @Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.ok(ownerMenuService.renameCategory(principal, id, request));
    }

    @PutMapping("/reorder")
    public ResponseEntity<List<CategoryResponse>> reorder(@AuthenticationPrincipal OwnerPrincipal principal,
                                                          @Valid @RequestBody ReorderCategoriesRequest request) {
        return ResponseEntity.ok(ownerMenuService.reorderCategories(principal, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal OwnerPrincipal principal,
                                       @PathVariable UUID id) {
        ownerMenuService.deleteCategory(principal, id);
        return ResponseEntity.noContent().build();
    }
}
