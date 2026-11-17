package br.com.bymed.logistica.product;

import br.com.bymed.logistica.item.Item;
import br.com.bymed.logistica.item.ItemRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Objects;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ItemRepository itemRepository;

    public ProductService(
            ProductRepository productRepository,
            ItemRepository itemRepository
    ) {
        this.productRepository = productRepository;
        this.itemRepository = itemRepository;
    }

    @Transactional(readOnly = true)
    public Object listar() {
        return productRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Product buscar(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Produto não encontrado."
                ));
    }

    @Transactional
    public Product criar(ProductRequest request, String usuario) {
        validarNome(request.nome());

        boolean composto = Boolean.TRUE.equals(request.composto());

        validarComposicao(composto, request.componentesJson());

        String codigoEstoque = validarCodigoEstoque(
                composto, request.codigoEstoque()
        );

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

        return productRepository.save(produto);
    }

    @Transactional
    public Product atualizar(Long id, ProductRequest request) {
        Product produto = buscar(id);

        if (request.nome() != null) {
            validarNome(request.nome());
            produto.nome = request.nome().trim();
        }

        if (request.imagemUrl() != null) {
            produto.imagemUrl = normalizar(request.imagemUrl());
        }

        if (request.composto() != null) {
            produto.composto = request.composto();
        }

        if (request.componentesJson() != null) {
            produto.componentesJson = request.componentesJson();
        }

        if (request.montagemJson() != null) {
            produto.montagemJson = request.montagemJson();
        }

        if (request.skuEcommerce() != null) {
            produto.skuEcommerce = normalizar(request.skuEcommerce());
        }

        if (request.codigoEstoque() != null) {
            produto.codigoEstoque = normalizar(request.codigoEstoque());
        }

        if (request.ativo() != null) {
            produto.ativo = request.ativo();
        }

        validarComposicao(
                Boolean.TRUE.equals(produto.composto),
                produto.componentesJson
        );

        produto.codigoEstoque = validarCodigoEstoque(
                Boolean.TRUE.equals(produto.composto),
                produto.codigoEstoque
        );

        validarSkuUnico(produto.skuEcommerce, id);

        return productRepository.save(produto);
    }

    @Transactional
    public void excluir(Long id) {
        Product produto = buscar(id);
        productRepository.delete(produto);
    }

    private void validarNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Informe o nome do produto."
            );
        }
    }

    private void validarComposicao(boolean composto, JsonNode componentes) {
        if (composto && (
                componentes == null ||
                !componentes.isArray() ||
                componentes.isEmpty()
        )) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Produto composto precisa de pelo menos um componente."
            );
        }
    }

    private String validarCodigoEstoque(boolean composto, String codigo) {
        if (composto) {
            return normalizar(codigo);
        }

        String valor = normalizar(codigo);

        if (valor == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Informe o código de estoque para produto simples."
            );
        }

        Item item = itemRepository.findByCodigoInterno(valor)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Código de estoque não encontrado nos Itens."
                ));

        return item.codigoInterno;
    }

    private void validarSkuUnico(String sku, Long produtoAtualId) {
        if (sku == null) {
            return;
        }

        productRepository.findBySkuEcommerce(sku).ifPresent(existente -> {
            if (!Objects.equals(existente.id, produtoAtualId)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "SKU do e-commerce já vinculado a outro produto."
                );
            }
        });
    }

    private String normalizar(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return valor.trim();
    }
}
