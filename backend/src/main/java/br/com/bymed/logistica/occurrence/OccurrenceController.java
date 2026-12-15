package br.com.bymed.logistica.occurrence;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Expõe os endpoints REST de `Occurrence` e encaminha as operações para os serviços da aplicação.
 */
@RestController
@RequestMapping("/api/v1/occurrences")
public class OccurrenceController {
    private final OccurrenceService service;

    public OccurrenceController(OccurrenceService service) {
        this.service = service;
    }

    @GetMapping
    public List<Occurrence> listar(
        @RequestParam(required = false) String status,
        @RequestParam(required = false, name = "pedido_numero") String pedidoNumero
    ) {
        return service.listar(status, pedidoNumero);
    }

    @GetMapping("/{id}")
    public Occurrence buscar(@PathVariable Long id) {
        return service.buscar(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public Occurrence criar(@Valid @RequestBody OccurrenceRequest request) {
        return service.criar(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public Occurrence atualizar(@PathVariable Long id, @Valid @RequestBody OccurrenceRequest request) {
        return service.atualizar(id, request);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public Occurrence atualizarStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return service.atualizarStatus(id, body.get("status"));
    }
}
