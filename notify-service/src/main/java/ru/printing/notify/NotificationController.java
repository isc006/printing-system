package ru.printing.notify;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
class NotificationController {
    private static final Logger LOG = LoggerFactory.getLogger(NotificationController.class);
    private static final int CAPACITY = 100;
    private final ArrayDeque<String> recent = new ArrayDeque<>();

    record Notification(@NotBlank @Size(max = 300) String message) {}

    @GetMapping("/health")
    Map<String, String> health() {
        return Map.of("status", "ok", "service", "notify-service");
    }

    @GetMapping("/notifications")
    synchronized List<String> notifications() {
        return List.copyOf(recent);
    }

    @PostMapping("/notify")
    @ResponseStatus(HttpStatus.ACCEPTED)
    synchronized Map<String, Object> send(@Valid @RequestBody Notification notification) {
        String message = notification.message().strip().replaceAll("\\p{Cntrl}", " ");
        if (recent.size() == CAPACITY) {
            recent.removeFirst();
        }
        recent.addLast(Instant.now() + " " + message);
        LOG.info("УВЕДОМЛЕНИЕ для «Служба курьеров»: {}", message);
        return Map.of("status", "sent", "total", recent.size());
    }
}
