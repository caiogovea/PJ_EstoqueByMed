package br.com.bymed.logistica.sale;

import br.com.bymed.logistica.sale.dto.SaleImportRequest;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Expõe os endpoints REST de `SaleLot` e encaminha as operações para os serviços da aplicação.
 */
@RestController
@RequestMapping("/api/v1/sales")
public class SaleLotController {

    private final SaleLotService saleLotService;

    public SaleLotController(SaleLotService saleLotService) { this.saleLotService = saleLotService; }

    @GetMapping("/lots")
    public List<?> listar() { return saleLotService.listar(); }

    @GetMapping("/lots/{barcode}")
    public Object buscar(@PathVariable String barcode) { return saleLotService.buscarPorBarcode(barcode); }

    @GetMapping("/orders/{pedidoNumero}")
    public Map<String, Object> buscarPorPedido(@PathVariable String pedidoNumero) {
        return saleLotService.buscarPorPedido(pedidoNumero);
    }

    @PostMapping("/import")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO', 'OPERACIONAL')")
    public Map<String, Object> importar(@Valid @RequestBody SaleImportRequest request) {
        return saleLotService.importar(request);
    }

    @GetMapping("/lots/{barcode}/preview")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO', 'OPERACIONAL')")
    public Map<String, Object> visualizarBipagem(@PathVariable String barcode) {
        return saleLotService.visualizarBipagem(barcode);
    }

    @PostMapping("/lots/{barcode}/confirm")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO', 'OPERACIONAL')")
    public Map<String, Object> confirmarBipagem(@PathVariable String barcode, @RequestBody(required = false) JsonNode body) {
        JsonNode montagem = body == null ? null : body.get("montagem_ajustada");
        return saleLotService.confirmarBipagem(barcode, montagem);
    }

    @PostMapping("/lots/{barcode}/cancel")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public Map<String, Object> cancelar(@PathVariable String barcode) {
        return saleLotService.cancelar(barcode);
    }
}
