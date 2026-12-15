package br.com.bymed.logistica.item;

import br.com.bymed.logistica.item.dto.ItemRequest;
import br.com.bymed.logistica.item.dto.ItemResponse;
import java.util.Map;
import br.com.bymed.logistica.item.dto.ReclassifyItemRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * Expõe os endpoints REST de `Item` e encaminha as operações para os serviços da aplicação.
 */
@RestController
@RequestMapping("/api/v1/items")
public class ItemController {

    private final ItemService service;
    private final ItemImportService importService;

    public ItemController(
        ItemService service,
        ItemImportService importService
    ) {
        this.service = service;
        this.importService = importService;
    }

    @GetMapping
    public List<ItemResponse> listar(@RequestParam(required = false) String q) {
        return service.listar(q);
    }


    @PostMapping("/import")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public Map<String, Object> importar(
        @RequestBody List<Map<String, Object>> linhas,
        Authentication authentication
    ) {
        return importService.importar(
            linhas,
            authentication != null ? authentication.getName() : null
        );
    }

    @GetMapping("/{id}")
    public ItemResponse buscar(@PathVariable Long id) {
        return service.buscar(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public ItemResponse criar(
        @Valid @RequestBody ItemRequest request,
        Authentication authentication
    ) {
        return service.criar(
            request,
            authentication != null ? authentication.getName() : null
        );
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public ItemResponse atualizar(
        @PathVariable Long id,
        @Valid @RequestBody ItemRequest request
    ) {
        return service.atualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public void excluir(@PathVariable Long id) {
        service.excluir(id);
    }

    @PatchMapping("/{id}/classification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public void reclassificar(
        @PathVariable Long id,
        @RequestBody ReclassifyItemRequest request
    ) {
        service.reclassificar(id, request.especificacao());
    }
}
