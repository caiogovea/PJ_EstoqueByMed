package br.com.bymed.logistica.product;

import br.com.bymed.logistica.audit.AuditActions;
import br.com.bymed.logistica.audit.AuditEventPublisher;
import br.com.bymed.logistica.item.Item;
import br.com.bymed.logistica.item.ItemRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Implementa as regras de negócio relacionadas a `Product`.
 */
@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ItemRepository itemRepository;
    private final AuditEventPublisher auditPublisher;

    public ProductService(
        ProductRepository productRepository,
        ItemRepository itemRepository,
        AuditEventPublisher auditPublisher
    ) {
        this.productRepository = productRepository;
        this.itemRepository = itemRepository;
        this.auditPublisher = auditPublisher;
    }

    @Transactional(readOnly = true)
    public List<Product> listar(boolean somenteAtivos) {
        return somenteAtivos ? productRepository.findByAtivoTrue() : productRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Product buscar(Long id) {
        return productRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Produto não encontrado."));
    }

    @Transactional
    public Product criar(ProductRequest request, String usuario) {
        validarNome(request.nome());
        boolean composto = Boolean.TRUE.equals(request.composto());
        validarComposicao(composto, request.componentesJson());
        String codigoEstoque = validarCodigoEstoque(composto, request.codigoEstoque());
        String sku = normalizar(request.skuEcommerce());
        validarSkuUnico(sku, null);

        Product produto = new Product();
        produto.nome = request.nome().trim();
        produto.imagemUrl = normalizar(request.imagemUrl());
        produto.composto = composto;
        produto.componentesJson = request.componentesJson();
        produto.montagemJson = request.montagemJson();
        produto.skuEcommerce = sku;
        produto.codigoEstoque = codigoEstoque;
        produto.ativo = true;
        produto.createdBy = usuario;

        Product saved = productRepository.save(produto);
        auditPublisher.publicar(AuditActions.PRODUCT_CREATED, Map.of("id", saved.id, "nome", saved.nome));
        return saved;
    }

    @Transactional
    public Product atualizar(Long id, ProductRequest request) {
        Product produto = buscar(id);
        if (request.nome() != null) { validarNome(request.nome()); produto.nome = request.nome().trim(); }
        if (request.imagemUrl() != null) produto.imagemUrl = normalizar(request.imagemUrl());
        if (request.composto() != null) produto.composto = request.composto();
        if (request.componentesJson() != null) produto.componentesJson = request.componentesJson();
        if (request.montagemJson() != null) produto.montagemJson = request.montagemJson();
        if (request.skuEcommerce() != null) produto.skuEcommerce = normalizar(request.skuEcommerce());
        if (request.codigoEstoque() != null) produto.codigoEstoque = normalizar(request.codigoEstoque());
        if (request.ativo() != null) produto.ativo = request.ativo();

        validarComposicao(Boolean.TRUE.equals(produto.composto), produto.componentesJson);
        produto.codigoEstoque = validarCodigoEstoque(Boolean.TRUE.equals(produto.composto), produto.codigoEstoque);
        validarSkuUnico(produto.skuEcommerce, id);

        Product saved = productRepository.save(produto);
        auditPublisher.publicar(AuditActions.PRODUCT_UPDATED, Map.of("id", saved.id, "nome", saved.nome));
        return saved;
    }

    @Transactional
    public void excluir(Long id) {
        Product produto = buscar(id);
        productRepository.delete(produto);
        auditPublisher.publicar(AuditActions.PRODUCT_DELETED, Map.of("id", id));
    }

    private void validarNome(String nome) {
        if (nome == null || nome.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o nome do produto.");
    }

    private void validarComposicao(boolean composto, JsonNode componentes) {
        if (composto && (componentes == null || !componentes.isArray() || componentes.isEmpty())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Produto composto precisa de pelo menos um componente.");
        }
    }

    private String validarCodigoEstoque(boolean composto, String codigo) {
        if (composto) return normalizar(codigo);
        String valor = normalizar(codigo);
        if (valor == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o código de estoque para produto simples.");
        }
        Item item = itemRepository.findByCodigoInterno(valor)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Código de estoque não encontrado nos Itens."));
        return item.codigoInterno;
    }

    private void validarSkuUnico(String sku, Long produtoAtualId) {
        if (sku == null) return;
        productRepository.findBySkuEcommerce(sku).ifPresent(existente -> {
            if (!Objects.equals(existente.id, produtoAtualId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "SKU do e-commerce já vinculado a outro produto.");
            }
        });
    }

    private String normalizar(String valor) {
        return (valor == null || valor.isBlank()) ? null : valor.trim();
    }
}
