package ru.printing.clients;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/clients")
class ClientsController {
    private static final String COLUMNS = "id, full_name AS \"fullName\", phone";
    private final JdbcClient database;

    ClientsController(JdbcClient database) {
        this.database = database;
    }

    record Client(long id, String fullName, String phone) {}

    record ClientDetails(
            @NotBlank @Size(max = 160) String fullName,
            @NotBlank @Pattern(regexp = "[+0-9 ()-]{5,32}") String phone) {}

    @GetMapping
    List<Client> list() {
        return database.sql("SELECT " + COLUMNS + " FROM clients ORDER BY id").query(Client.class).list();
    }

    @GetMapping("/{id}")
    Client find(@PathVariable long id) {
        return database.sql("SELECT " + COLUMNS + " FROM clients WHERE id = :id")
                .param("id", id).query(Client.class).optional().orElseThrow(ClientsController::missingClient);
    }

    @PostMapping
    ResponseEntity<Client> create(@Valid @RequestBody ClientDetails details) {
        var client = database.sql("INSERT INTO clients (full_name, phone) VALUES (:name, :phone) RETURNING " + COLUMNS)
                .param("name", details.fullName().strip()).param("phone", details.phone().strip())
                .query(Client.class).single();
        return ResponseEntity.created(URI.create("/api/clients/" + client.id())).body(client);
    }

    @PutMapping("/{id}")
    Client update(@PathVariable long id, @Valid @RequestBody ClientDetails details) {
        return database.sql("UPDATE clients SET full_name = :name, phone = :phone WHERE id = :id RETURNING " + COLUMNS)
                .param("name", details.fullName().strip()).param("phone", details.phone().strip()).param("id", id)
                .query(Client.class).optional().orElseThrow(ClientsController::missingClient);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable long id) {
        try {
            int removed = database.sql("DELETE FROM clients WHERE id = :id").param("id", id).update();
            if (removed == 0) {
                throw missingClient();
            }
        } catch (DataIntegrityViolationException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Client has print orders");
        }
    }

    private static ResponseStatusException missingClient() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Client not found");
    }
}
