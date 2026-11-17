package br.com.bymed.logistica.item;

import br.com.bymed.logistica.item.dto.ItemRequest;
import br.com.bymed.logistica.item.dto.ItemResponse;
import br.com.bymed.logistica.item.dto.ReclassifyItemRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/items")
public class ItemController {

    private final ItemService service;

    public ItemController(ItemService service) {
        this.service = service;
    }

    @GetMapping
    public List<ItemResponse> listar(
        @RequestParam(required = false) String q
    ) {
        return service.listar(q);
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
        @RequestBody ItemRequest request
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
