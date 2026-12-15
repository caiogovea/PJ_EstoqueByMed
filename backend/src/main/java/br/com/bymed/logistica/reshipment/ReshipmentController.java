package br.com.bymed.logistica.reshipment;

import br.com.bymed.logistica.reshipment.dto.ReshipmentCreateRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Expõe os endpoints REST de `Reshipment` e encaminha as operações para os serviços da aplicação.
 */
@RestController
@RequestMapping("/api/v1/reshipments")
public class ReshipmentController {

    private final ReshipmentService service;

    public ReshipmentController(ReshipmentService service) { this.service = service; }

    @GetMapping
    public List<?> listar() { return service.listar(); }

    @GetMapping("/{barcode}")
    public Object buscar(@PathVariable String barcode) { return service.buscar(barcode); }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO', 'OPERACIONAL')")
    public Map<String, Object> criar(@Valid @RequestBody ReshipmentCreateRequest request) {
        return service.criar(request);
    }

    @PostMapping("/{barcode}/confirm")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO', 'OPERACIONAL')")
    public Map<String, Object> confirmar(@PathVariable String barcode) {
        return service.confirmar(barcode);
    }

    @PostMapping("/{barcode}/cancel")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public Map<String, Object> cancelar(@PathVariable String barcode) {
        return service.cancelar(barcode);
    }
}
