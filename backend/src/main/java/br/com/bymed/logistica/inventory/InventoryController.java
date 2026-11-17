package br.com.bymed.logistica.inventory;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/inventories")
public class InventoryController {
    private final InventoryService service;

    public InventoryController(InventoryService service) {
        this.service = service;
    }

    @GetMapping
    public List<Inventory> listar(@RequestParam(required = false) String status) {
        return service.listar(status);
    }

    @GetMapping("/{id}")
    public Inventory buscar(@PathVariable Long id) {
        return service.buscar(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO', 'OPERACIONAL')")
    public Inventory criar(@Valid @RequestBody InventoryRequest request) {
        return service.criar(request);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public Inventory aprovar(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        String nome = body == null ? null : body.get("nome");
        return service.aprovar(id, nome);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public Inventory rejeitar(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return service.rejeitar(id, body.get("motivo"));
    }
}
