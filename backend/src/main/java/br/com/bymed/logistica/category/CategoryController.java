package br.com.bymed.logistica.category;

import br.com.bymed.logistica.category.dto.CategoryRequest;
import br.com.bymed.logistica.category.dto.CategoryResponse;
import br.com.bymed.logistica.security.CurrentUserContext;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Expõe os endpoints REST de `Category` e encaminha as operações para os serviços da aplicação.
 */
@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

    private final CategoryService categoryService;
    private final CurrentUserContext currentUserContext;

    public CategoryController(
        CategoryService categoryService,
        CurrentUserContext currentUserContext
    ) {
        this.categoryService = categoryService;
        this.currentUserContext = currentUserContext;
    }

    @GetMapping
    public List<CategoryResponse> findAll() {
        return categoryService.findAll();
    }

    @GetMapping("/{id}")
    public CategoryResponse findById(@PathVariable Long id) {
        return categoryService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public CategoryResponse create(@Valid @RequestBody CategoryRequest request) {
        return categoryService.create(request, currentUserContext.requireAccount());
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public CategoryResponse update(
        @PathVariable Long id,
        @Valid @RequestBody CategoryRequest request
    ) {
        return categoryService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public Map<String, Object> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return Map.of(
            "success", true,
            "message", "Categoria desativada com sucesso."
        );
    }
}
