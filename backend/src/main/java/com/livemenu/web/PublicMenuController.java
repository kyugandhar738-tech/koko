package com.livemenu.web;

import com.livemenu.service.PublicMenuService;
import com.livemenu.web.dto.MenuDtos.PublicMenuResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/public/menus")
public class PublicMenuController {

    private final PublicMenuService publicMenuService;

    public PublicMenuController(PublicMenuService publicMenuService) {
        this.publicMenuService = publicMenuService;
    }

    @GetMapping("/{slug}")
    public ResponseEntity<PublicMenuResponse> getMenu(@PathVariable String slug) {
        return ResponseEntity.ok(publicMenuService.getPublicMenu(slug));
    }

    @GetMapping(value = "/{slug}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> subscribe(@PathVariable String slug) {
        SseEmitter emitter = publicMenuService.subscribe(slug);
        return ResponseEntity.ok()
                .header("Cache-Control", "no-cache")
                .header("X-Accel-Buffering", "no")
                .body(emitter);
    }
}
