package br.com.bymed.logistica.product;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Expõe os endpoints REST de `Product` e encaminha as operações para os serviços da aplicação.
 */
@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public List<Product> listar(@RequestParam(defaultValue = "false") boolean somenteAtivos) {
        return productService.listar(somenteAtivos);
    }

    @GetMapping("/{id}")
    public Product buscar(@PathVariable Long id) { return productService.buscar(id); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public Product criar(@Valid @RequestBody ProductRequest request, Authentication authentication) {
        return productService.criar(request, authentication != null ? authentication.getName() : null);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public Product atualizar(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        return productService.atualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public void excluir(@PathVariable Long id) { productService.excluir(id); }
}
