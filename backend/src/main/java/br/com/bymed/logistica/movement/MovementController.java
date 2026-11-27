package br.com.bymed.logistica.movement;

import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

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
}
