package com.livemenu.web;

import com.livemenu.security.OwnerPrincipal;
import com.livemenu.service.OwnerMenuService;
import com.livemenu.service.OwnerMenuService.QrDownload;
import com.livemenu.web.dto.MenuDtos.RestaurantProfileResponse;
import com.livemenu.web.dto.MenuDtos.UpdateRestaurantRequest;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/owner/restaurant")
public class OwnerRestaurantController {

    private final OwnerMenuService ownerMenuService;

    public OwnerRestaurantController(OwnerMenuService ownerMenuService) {
        this.ownerMenuService = ownerMenuService;
    }

    @GetMapping
    public ResponseEntity<RestaurantProfileResponse> getProfile(@AuthenticationPrincipal OwnerPrincipal principal) {
        return ResponseEntity.ok(ownerMenuService.getRestaurant(principal));
    }

    @PutMapping
    public ResponseEntity<RestaurantProfileResponse> updateProfile(
            @AuthenticationPrincipal OwnerPrincipal principal,
            @Valid @RequestBody UpdateRestaurantRequest request) {
        return ResponseEntity.ok(ownerMenuService.updateRestaurant(principal, request));
    }

    @PostMapping(value = "/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<RestaurantProfileResponse> uploadLogo(
            @AuthenticationPrincipal OwnerPrincipal principal,
            @RequestPart("file") MultipartFile file) {
        return ResponseEntity.ok(ownerMenuService.updateLogo(principal, file));
    }

    @GetMapping(value = "/qr", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> downloadQr(@AuthenticationPrincipal OwnerPrincipal principal) {
        QrDownload qr = ownerMenuService.getQrPng(principal);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.IMAGE_PNG);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("livemenu-" + qr.slug() + "-qr.png")
                .build());
        return ResponseEntity.ok().headers(headers).body(qr.pngBytes());
    }
}
