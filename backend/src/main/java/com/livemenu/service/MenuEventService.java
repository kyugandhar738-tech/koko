package com.livemenu.service;

import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

@Service
public class MenuEventService {

    public record MenuUpdatedEvent(UUID restaurantId) {}

    private final Map<UUID, CopyOnWriteArrayList<SseEmitter>> emittersByRestaurant = new ConcurrentHashMap<>();
    private final ScheduledExecutorService heartbeatExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "sse-heartbeat");
        t.setDaemon(true);
        return t;
    });

    public MenuEventService() {
        heartbeatExecutor.scheduleAtFixedRate(this::sendHeartbeats, 25, 25, TimeUnit.SECONDS);
    }

    @PreDestroy
    public void shutdown() {
        heartbeatExecutor.shutdownNow();
    }

    public SseEmitter subscribe(UUID restaurantId) {
        SseEmitter emitter = new SseEmitter(0L);
        CopyOnWriteArrayList<SseEmitter> list = emittersByRestaurant
                .computeIfAbsent(restaurantId, k -> new CopyOnWriteArrayList<>());
        list.add(emitter);

        Runnable cleanup = () -> removeEmitter(restaurantId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(ex -> cleanup.run());

        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data(Instant.now().toString()));
        } catch (IOException ex) {
            cleanup.run();
        }
        return emitter;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMenuUpdated(MenuUpdatedEvent event) {
        publishMenuUpdated(event.restaurantId());
    }

    public void publishMenuUpdated(UUID restaurantId) {
        List<SseEmitter> list = emittersByRestaurant.get(restaurantId);
        if (list == null || list.isEmpty()) {
            return;
        }
        String payload = Instant.now().toString();
        for (SseEmitter emitter : list) {
            try {
                emitter.send(SseEmitter.event()
                        .name("menu-updated")
                        .data(payload));
            } catch (IOException ex) {
                removeEmitter(restaurantId, emitter);
            }
        }
    }

    private void sendHeartbeats() {
        for (Map.Entry<UUID, CopyOnWriteArrayList<SseEmitter>> entry : emittersByRestaurant.entrySet()) {
            UUID restaurantId = entry.getKey();
            for (SseEmitter emitter : entry.getValue()) {
                try {
                    emitter.send(SseEmitter.event().comment("heartbeat"));
                } catch (IOException ex) {
                    removeEmitter(restaurantId, emitter);
                }
            }
        }
    }

    private void removeEmitter(UUID restaurantId, SseEmitter emitter) {
        CopyOnWriteArrayList<SseEmitter> list = emittersByRestaurant.get(restaurantId);
        if (list != null) {
            list.remove(emitter);
            if (list.isEmpty()) {
                emittersByRestaurant.remove(restaurantId, list);
            }
        }
    }
}
