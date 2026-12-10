package ru.printing.orders;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/print-orders")
class PrintOrdersController {
    private static final Logger LOG = LoggerFactory.getLogger(PrintOrdersController.class);
    private static final String COLUMNS = "id, client_id AS \"clientId\", product, paper, copies, ready";

    private final JdbcClient database;
    private final OrderCache cache;
    private final RestClient clients;
    private final RestClient notifications;

    PrintOrdersController(JdbcClient database, OrderCache cache, RestClient.Builder builder,
                          @Value("${CLIENTS_URL:http://clients:8080}") String clientsUrl,
                          @Value("${NOTIFY_URL:http://notify:8080}") String notifyUrl) {
        this.database = database;
        this.cache = cache;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(3));
        clients = builder.clone().requestFactory(factory).baseUrl(clientsUrl).build();
        notifications = builder.clone().requestFactory(factory).baseUrl(notifyUrl).build();
    }

    record Details(
            @NotNull @Positive Long clientId,
            @NotBlank @Size(max = 160) String product,
            @NotBlank @Size(max = 100) String paper,
            @NotNull @Positive Integer copies,
            Boolean ready) {}

    @GetMapping
    ResponseEntity<List<PrintOrder>> list() {
        var result = cache.read(() -> database.sql("SELECT " + COLUMNS + " FROM print_orders ORDER BY id")
                .query(PrintOrder.class).list());
        return ResponseEntity.ok().header("X-Cache", result.hit() ? "HIT" : "MISS").body(result.orders());
    }

    @GetMapping("/{id}")
    PrintOrder find(@PathVariable long id) {
        return database.sql("SELECT " + COLUMNS + " FROM print_orders WHERE id = :id")
                .param("id", id).query(PrintOrder.class).optional().orElseThrow(PrintOrdersController::missingOrder);
    }

    @PostMapping
    ResponseEntity<PrintOrder> create(@Valid @RequestBody Details details) {
        requireClient(details.clientId());
        PrintOrder order;
        try {
            order = bind(database.sql("INSERT INTO print_orders (client_id, product, paper, copies, ready) "
                    + "VALUES (:client, :product, :paper, :copies, :ready) RETURNING " + COLUMNS), details)
                    .query(PrintOrder.class).single();
        } catch (DataIntegrityViolationException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Client changed during creation");
        }
        cache.invalidate();
        announce(order);
        return ResponseEntity.created(URI.create("/api/print-orders/" + order.id())).body(order);
    }

    @PutMapping("/{id}")
    PrintOrder update(@PathVariable long id, @Valid @RequestBody Details details) {
        requireClient(details.clientId());
        try {
            var order = bind(database.sql("UPDATE print_orders SET client_id = :client, product = :product, "
                    + "paper = :paper, copies = :copies, ready = :ready WHERE id = :id RETURNING " + COLUMNS), details)
                    .param("id", id).query(PrintOrder.class).optional().orElseThrow(PrintOrdersController::missingOrder);
            cache.invalidate();
            return order;
        } catch (DataIntegrityViolationException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Client changed during update");
        }
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable long id) {
        if (database.sql("DELETE FROM print_orders WHERE id = :id").param("id", id).update() == 0) {
            throw missingOrder();
        }
        cache.invalidate();
    }

    private JdbcClient.StatementSpec bind(JdbcClient.StatementSpec query, Details details) {
        return query.param("client", details.clientId()).param("product", details.product().strip())
                .param("paper", details.paper().strip()).param("copies", details.copies())
                .param("ready", Boolean.TRUE.equals(details.ready()));
    }

    private void requireClient(long id) {
        try {
            clients.get().uri("/clients/{id}", id).retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.NotFound error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Client does not exist");
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Client service unavailable");
        }
    }

    private void announce(PrintOrder order) {
        String message = "Новая запись — заказ печати #" + order.id() + ": " + order.product()
                + " (клиент id=" + order.clientId() + ")";
        try {
            notifications.post().uri("/notify").body(Map.of("message", message)).retrieve().toBodilessEntity();
        } catch (RestClientException error) {
            LOG.warn("Order {} was saved. Notification failed ({})", order.id(), error.getClass().getSimpleName());
        }
    }

    private static ResponseStatusException missingOrder() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Print order not found");
    }
}
