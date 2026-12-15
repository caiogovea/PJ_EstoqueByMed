package br.com.bymed.logistica.entry;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Expõe os endpoints REST de `NFEntry` e encaminha as operações para os serviços da aplicação.
 */
@RestController
@RequestMapping("/api/v1/nf-entries")
public class NFEntryController {

    private final NFEntryService nfEntryService;

    public NFEntryController(NFEntryService nfEntryService) { this.nfEntryService = nfEntryService; }

    @GetMapping
    public List<NFEntryResponse> listar() { return nfEntryService.listar(); }

    @GetMapping("/{id}")
    public NFEntryResponse buscar(@PathVariable Long id) { return nfEntryService.buscar(id); }

    @GetMapping("/item/{itemId}")
    public List<NFEntryResponse> listarPorItem(@PathVariable Long itemId) { return nfEntryService.listarPorItem(itemId); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public NFEntryResponse registrar(@Valid @RequestBody NFEntryRequest request) {
        return nfEntryService.registrar(request);
    }

    @PostMapping("/{id}/reverse")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public NFEntryResponse estornar(@PathVariable Long id) {
        return nfEntryService.estornar(id);
    }
}
