package br.com.bymed.logistica.product;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public Object listar() {
        return productService.listar();
    }

    @GetMapping("/{id}")
    public Product buscar(@PathVariable Long id) {
        return productService.buscar(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public Product criar(
            @RequestBody ProductRequest request,
            org.springframework.security.core.Authentication authentication
    ) {
        return productService.criar(
                request,
                authentication != null ? authentication.getName() : null
        );
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public Product atualizar(
            @PathVariable Long id,
            @RequestBody ProductRequest request
    ) {
        return productService.atualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public void excluir(@PathVariable Long id) {
        productService.excluir(id);
    }
}
