package ru.ithub.app;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/print-orders")
public class PrintOrderController {

    private final PrintOrderRepository repository;
    private final StringRedisTemplate redis;
    private final RestTemplate restTemplate;

    @Value("${services.clients-url}")
    private String clientsUrl;

    @Value("${services.notify-url}")
    private String notifyUrl;

    public PrintOrderController(PrintOrderRepository repository,
                                StringRedisTemplate redis) {
        this.repository = repository;
        this.redis = redis;
        this.restTemplate = new RestTemplate();
    }

    @GetMapping
    public List<PrintOrder> list() {
        return repository.findAll();
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody PrintOrder order) {
        // 1. Проверяем, что клиент существует
        try {
            String url = clientsUrl + "/api/clients/" + order.getClientId();
            Map<?, ?> client = restTemplate.getForObject(url, Map.class);
            if (client == null) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Клиент не найден"));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Клиент не найден: " + e.getMessage()));
        }

        // 2. Сохраняем заказ
        PrintOrder saved = repository.save(order);

        // 3. Отправляем уведомление
        try {
            String message = "Новый заказ печати №" + saved.getId()
                    + " — " + saved.getProduct()
                    + ", тираж " + saved.getCopies();
            restTemplate.postForObject(
                    notifyUrl + "/api/notifications",
                    Map.of("message", message),
                    Map.class
            );
        } catch (Exception e) {
            // уведомление не критично — просто игнорируем ошибку
        }

        // 4. Сбрасываем кэш списка
        redis.delete("print-orders:all");

        return ResponseEntity.ok(saved);
    }
}
