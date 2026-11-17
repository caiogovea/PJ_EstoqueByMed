
package br.com.bymed.logistica.sale;

import br.com.bymed.logistica.sale.dto.SaleImportRequest;

import jakarta.validation.Valid;
import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/sales")
public class SaleLotController {

    private final SaleLotService saleLotService;

    public SaleLotController(SaleLotService saleLotService) {
        this.saleLotService = saleLotService;
    }

    @GetMapping("/lots")
    public ResponseEntity<?> listar() {
        return ResponseEntity.ok(saleLotService.listar());
    }

    @GetMapping("/lots/{barcode}")
    public ResponseEntity<?> buscar(@PathVariable String barcode) {
        return ResponseEntity.ok(
            saleLotService.buscarPorBarcode(barcode)
        );
    }

    @PostMapping("/import")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public ResponseEntity<Map<String, Object>> importar(
        @Valid @RequestBody SaleImportRequest request
    ) {
        return ResponseEntity.ok(
            saleLotService.importar(request)
        );
    }

    @GetMapping("/lots/{barcode}/preview")
    public ResponseEntity<Map<String, Object>> visualizarBipagem(
        @PathVariable String barcode
    ) {
        return ResponseEntity.ok(
            saleLotService.visualizarBipagem(barcode)
        );
    }

    @PostMapping("/lots/{barcode}/confirm")
    public ResponseEntity<Map<String, Object>> confirmarBipagem(
        @PathVariable String barcode,
        @RequestBody(required = false) JsonNode body
    ) {
        JsonNode montagem = body == null
            ? null
            : body.get("montagem_ajustada");

        return ResponseEntity.ok(
            saleLotService.confirmarBipagem(barcode, montagem)
        );
    }
}
