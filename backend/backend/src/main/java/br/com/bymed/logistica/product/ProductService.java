package br.com.bymed.logistica.product;

import br.com.bymed.logistica.item.Item;
import br.com.bymed.logistica.item.ItemRepository;
import br.com.bymed.logistica.product.dto.ProductRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ItemRepository itemRepository;
    private final ObjectMapper objectMapper;

    public ProductService(
            ProductRepository productRepository,
            ItemRepository itemRepository,
            ObjectMapper objectMapper
    ) {
        this.productRepository = productRepository;
        this.itemRepository = itemRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public Iterable<Product> findAll() {
        return productRepository.findByAtivoTrue();
    }

    @Transactional(readOnly = true)
    public Product findById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Produto não encontrado."));
    }

    @Transactional
    public Product create(ProductRequest request, String userId) {
        boolean composto = Boolean.TRUE.equals(request.composto());
        JsonNode componentes = normalizeArray(request.componentesJson());
        JsonNode montagem = normalizeArray(request.montagemJson());

        if (composto && componentes.isEmpty()) {
            throw new IllegalArgumentException(
                    "Produto composto precisa de pelo menos um componente."
            );
        }

        String codigoEstoque = normalize(request.codigoEstoque());
        if (!composto) {
            codigoEstoque = validateStockCode(codigoEstoque);
        }

        String sku = normalize(request.skuEcommerce());
        validateSku(sku, null);

        Product product = new Product();
        product.nome = request.nome().trim();
        product.imagemUrl = normalize(request.imagemUrl());
        product.composto = composto;
        product.componentesJson = componentes;
        product.montagemJson = montagem;
        product.skuEcommerce = sku;
        product.codigoEstoque = codigoEstoque;
        product.ativo = true;
        product.createdAt = LocalDateTime.now();
        product.createdBy = userId;

        return productRepository.save(product);
    }

    @Transactional
    public Product update(Long id, ProductRequest request) {
        Product product = findById(id);

        boolean composto = request.composto() == null
                ? Boolean.TRUE.equals(product.composto)
                : request.composto();

        String sku = request.skuEcommerce() == null
                ? product.skuEcommerce
                : normalize(request.skuEcommerce());

        validateSku(sku, id);

        String codigoEstoque = request.codigoEstoque() == null
                ? product.codigoEstoque
                : normalize(request.codigoEstoque());

        if (!composto) {
            codigoEstoque = validateStockCode(codigoEstoque);
        }

        product.nome = request.nome().trim();

        if (request.imagemUrl() != null) {
            product.imagemUrl = normalize(request.imagemUrl());
        }

        product.composto = composto;
        product.skuEcommerce = sku;
        product.codigoEstoque = codigoEstoque;

        if (request.componentesJson() != null) {
            product.componentesJson = normalizeArray(request.componentesJson());
        }

        if (request.montagemJson() != null) {
            product.montagemJson = normalizeArray(request.montagemJson());
        }

        if (composto && product.componentesJson == null) {
            product.componentesJson = objectMapper.createArrayNode();
        }

        if (composto && product.componentesJson.isEmpty()) {
            throw new IllegalArgumentException(
                    "Produto composto precisa de pelo menos um componente."
            );
        }

        return productRepository.save(product);
    }

    @Transactional
    public void delete(Long id) {
        Product product = findById(id);
        productRepository.delete(product);
    }

    private String validateStockCode(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            throw new IllegalArgumentException(
                    "Informe o código de estoque para produto simples."
            );
        }

        Item item = itemRepository.findByCodigoInterno(codigo)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Código de estoque \"" + codigo + "\" não encontrado nos Itens."
                ));

        return item.codigoInterno;
    }

    private void validateSku(String sku, Long currentId) {
        if (sku == null || sku.isBlank()) {
            return;
        }

        productRepository.findBySkuEcommerce(sku).ifPresent(existing -> {
            if (currentId == null || !existing.id.equals(currentId)) {
                throw new IllegalArgumentException(
                        "SKU do e-commerce já vinculado a outro produto."
                );
            }
        });
    }

    private JsonNode normalizeArray(JsonNode value) {
        if (value == null || value.isNull()) {
            return objectMapper.createArrayNode();
        }

        if (!value.isArray()) {
            throw new IllegalArgumentException(
                    "Componentes e montagem devem ser enviados como listas."
            );
        }

        return value.deepCopy();
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim();
    }
}
