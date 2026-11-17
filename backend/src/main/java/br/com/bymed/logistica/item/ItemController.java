
package br.com.bymed.logistica.item;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/items")
public class ItemController {

    private final ItemService itemService;

    public ItemController(ItemService itemService) {
        this.itemService = itemService;
    }

    @GetMapping
    public List<Item> listar() {
        return itemService.listar();
    }

    @GetMapping("/{id}")
    public Item buscar(@PathVariable Long id) {
        return itemService.buscar(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public ResponseEntity<Item> criar(
            @RequestBody ItemRequest request,
            Authentication authentication) {

        Item item = itemService.criar(request, authentication.getName());

        return ResponseEntity.status(HttpStatus.CREATED).body(item);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public Item atualizar(
            @PathVariable Long id,
            @RequestBody ItemRequest request,
            Authentication authentication) {

        return itemService.atualizar(
                id, request, authentication.getName());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public ResponseEntity<Void> excluir(
            @PathVariable Long id,
            Authentication authentication) {

        itemService.excluir(id, authentication.getName());

        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/classification")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public ResponseEntity<Void> reclassificar(
            @PathVariable Long id,
            @RequestBody Map<String, String> request,
            Authentication authentication) {

        itemService.reclassificar(
                id,
                request.get("especificacao"),
                authentication.getName());

        return ResponseEntity.noContent().build();
    }
}
