package ru.ithub.app;

import com.fasterxml.jackson.databind.ObjectMapper;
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
    private final ObjectMapper mapper = new ObjectMapper();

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
    public List<PrintOrder> list() throws Exception {
        String cached = redis.opsForValue().get("print-orders:all");
        if (cached != null) {
            return mapper.readValue(cached,
                    mapper.getTypeFactory().constructCollectionType(List.class, PrintOrder.class));
        }
        List<PrintOrder> orders = repository.findAll();
        redis.opsForValue().set("print-orders:all", mapper.writeValueAsString(orders));
        return orders;
    }

    @GetMapping("/{id}")
    public PrintOrder get(@PathVariable Long id) {
        return repository.findById(id).orElse(null);
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody PrintOrder order) {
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

        PrintOrder saved = repository.save(order);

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
            // уведомление не критично
        }

        redis.delete("print-orders:all");
        return ResponseEntity.ok(saved);
    }

    @PutMapping("/{id}")
    public ResponseEntity<PrintOrder> update(@PathVariable Long id, @RequestBody PrintOrder order) {
        return repository.findById(id)
                .map(existing -> {
                    existing.setClientId(order.getClientId());
                    existing.setProduct(order.getProduct());
                    existing.setPaper(order.getPaper());
                    existing.setCopies(order.getCopies());
                    existing.setReady(order.getReady());
                    PrintOrder saved = repository.save(existing);
                    redis.delete("print-orders:all");
                    return ResponseEntity.ok(saved);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        if (!repository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        repository.deleteById(id);
        redis.delete("print-orders:all");
        return ResponseEntity.noContent().build();
    }
}
