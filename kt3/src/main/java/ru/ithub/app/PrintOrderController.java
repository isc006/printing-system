package ru.ithub.app;

import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class PrintOrderController {

    private final List<Map<String, Object>> orders = new ArrayList<>();

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok", "service", "printing-container");
    }

    @GetMapping("/print-orders")
    public List<Map<String, Object>> list() {
        return orders;
    }

    @PostMapping("/print-orders")
    public Map<String, Object> create(@RequestBody Map<String, Object> order) {
        orders.add(order);
        return order;
    }
}
