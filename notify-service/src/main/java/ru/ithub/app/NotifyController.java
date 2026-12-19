package ru.ithub.app;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotifyController {

    private static final Logger log = LoggerFactory.getLogger(NotifyController.class);
    private final List<String> messages = new ArrayList<>();

    @PostMapping
    public Map<String, String> send(@RequestBody Map<String, String> body) {
        String message = body.getOrDefault("message", "без текста");
        messages.add(message);
        log.info("Уведомление для Службы курьеров: {}", message);
        return Map.of("status", "ok", "message", message);
    }

    @GetMapping
    public List<String> list() {
        return messages;
    }
}
