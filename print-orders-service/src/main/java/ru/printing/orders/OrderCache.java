package ru.printing.orders;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

@Component
class OrderCache {
    private static final Logger LOG = LoggerFactory.getLogger(OrderCache.class);
    private static final List<String> KEYS = List.of("print-orders:all", "print-orders:version");
    private static final DefaultRedisScript<Long> SAVE = new DefaultRedisScript<>("""
            if (redis.call('GET', KEYS[2]) or '0') ~= ARGV[1] then
                return 0
            end
            redis.call('SET', KEYS[1], ARGV[2], 'EX', 30)
            return 1
            """, Long.class);
    private static final DefaultRedisScript<Long> INVALIDATE = new DefaultRedisScript<>("""
            redis.call('DEL', KEYS[1])
            return redis.call('INCR', KEYS[2])
            """, Long.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    OrderCache(StringRedisTemplate redis, ObjectMapper json) {
        this.redis = redis;
        this.json = json;
    }

    record Result(List<PrintOrder> orders, boolean hit) {}

    Result read(Supplier<List<PrintOrder>> fetchOrders) {
        String generation = null;
        try {
            var values = redis.opsForValue();
            generation = values.get(KEYS.get(1));
            String payload = values.get(KEYS.getFirst());
            if (payload != null) {
                return new Result(json.readValue(payload, new TypeReference<>() {}), true);
            }
        } catch (DataAccessException | JsonProcessingException error) {
            LOG.warn("Cannot read the order cache ({})", error.getClass().getSimpleName());
            return new Result(fetchOrders.get(), false);
        }

        List<PrintOrder> orders = fetchOrders.get();
        try {
            redis.execute(SAVE, KEYS, generation == null ? "0" : generation, json.writeValueAsString(orders));
        } catch (DataAccessException | JsonProcessingException error) {
            LOG.warn("Cannot fill the order cache ({})", error.getClass().getSimpleName());
        }
        return new Result(orders, false);
    }

    void invalidate() {
        try {
            redis.execute(INVALIDATE, KEYS);
        } catch (DataAccessException error) {
            LOG.warn("Cannot invalidate the order cache. Existing entries expire after 30 seconds.");
        }
    }
}
