package com.livemenu.web;

import com.livemenu.security.OwnerPrincipal;
import com.livemenu.service.OwnerMenuService;
import com.livemenu.web.dto.MenuDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/items")
public class OwnerItemController {

    private final OwnerMenuService ownerMenuService;

    public OwnerItemController(OwnerMenuService ownerMenuService) {
        this.ownerMenuService = ownerMenuService;
    }

    @GetMapping
    public ResponseEntity<OwnerItemsOverviewResponse> list(@AuthenticationPrincipal OwnerPrincipal principal) {
        return ResponseEntity.ok(ownerMenuService.listItems(principal));
    }

    @PostMapping
    public ResponseEntity<OwnerItemResponse> create(@AuthenticationPrincipal OwnerPrincipal principal,
                                                    @Valid @RequestBody ItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ownerMenuService.createItem(principal, request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<OwnerItemResponse> update(@AuthenticationPrincipal OwnerPrincipal principal,
                                                    @PathVariable UUID id,
                                                    @Valid @RequestBody ItemRequest request) {
        return ResponseEntity.ok(ownerMenuService.updateItem(principal, id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal OwnerPrincipal principal,
                                       @PathVariable UUID id) {
        ownerMenuService.deleteItem(principal, id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/reorder")
    public ResponseEntity<List<OwnerItemResponse>> reorder(@AuthenticationPrincipal OwnerPrincipal principal,
                                                           @Valid @RequestBody ReorderItemsRequest request) {
        return ResponseEntity.ok(ownerMenuService.reorderItems(principal, request));
    }

    @PostMapping(value = "/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<OwnerItemResponse> uploadPhoto(@AuthenticationPrincipal OwnerPrincipal principal,
                                                         @PathVariable UUID id,
                                                         @RequestPart("file") MultipartFile file) {
        return ResponseEntity.ok(ownerMenuService.updateItemPhoto(principal, id, file));
    }

    @PostMapping("/{id}/drop")
    public ResponseEntity<OwnerItemResponse> dropForToday(@AuthenticationPrincipal OwnerPrincipal principal,
                                                          @PathVariable UUID id) {
        return ResponseEntity.ok(ownerMenuService.dropItemForToday(principal, id));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<OwnerItemResponse> restore(@AuthenticationPrincipal OwnerPrincipal principal,
                                                     @PathVariable UUID id) {
        return ResponseEntity.ok(ownerMenuService.restoreItem(principal, id));
    }
}
