package br.com.bymed.logistica.movement;

import br.com.bymed.logistica.movement.dto.ManualEntryRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Expõe os endpoints REST de `Movement` e encaminha as operações para os serviços da aplicação.
 */
@RestController
@RequestMapping("/api/v1/movements")
public class MovementController {

    private final MovementService service;

    public MovementController(MovementService service) {
        this.service = service;
    }

    @GetMapping
    public Page<Movement> listar(
        @RequestParam(required = false) String tipo,
        @RequestParam(required = false, name = "pedido_numero") String pedidoNumero,
        @RequestParam(required = false) String barcode,
        @RequestParam(defaultValue = "true") boolean incluirEstornadas,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        return service.listar(tipo, pedidoNumero, barcode, incluirEstornadas, page, size);
    }

    @GetMapping("/{id}")
    public Movement buscar(@PathVariable Long id) { return service.buscar(id); }

    @PostMapping("/manual-entry")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public Movement entradaManual(@Valid @RequestBody ManualEntryRequest request) {
        return service.registrarEntradaManual(request);
    }

    @PostMapping("/{id}/reverse")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public Movement estornar(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        return service.estornar(id, body != null ? body.get("motivo") : null);
    }
}
