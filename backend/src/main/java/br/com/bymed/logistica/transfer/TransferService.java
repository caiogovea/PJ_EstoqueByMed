package br.com.bymed.logistica.transfer;

import br.com.bymed.logistica.item.Item;
import br.com.bymed.logistica.item.ItemRepository;
import br.com.bymed.logistica.lot.TransferLot;
import br.com.bymed.logistica.lot.TransferLotRepository;
import br.com.bymed.logistica.movement.Movement;
import br.com.bymed.logistica.movement.MovementRepository;
import br.com.bymed.logistica.product.Product;
import br.com.bymed.logistica.product.ProductRepository;
import br.com.bymed.logistica.transfer.dto.TransferCreateRequest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class TransferService {

    private final TransferLotRepository lotRepository;
    private final ItemRepository itemRepository;
    private final ProductRepository productRepository;
    private final MovementRepository movementRepository;
    private final ObjectMapper mapper;

    public TransferService(
        TransferLotRepository lotRepository,
        ItemRepository itemRepository,
        ProductRepository productRepository,
        MovementRepository movementRepository,
        ObjectMapper mapper
    ) {
        this.lotRepository = lotRepository;
        this.itemRepository = itemRepository;
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<TransferLot> listar() {
        return lotRepository.findAll();
    }

    @Transactional(readOnly = true)
    public TransferLot buscar(String barcode) {
        return lotRepository.findByBarcode(barcode)
            .orElseThrow(() ->
                new EntityNotFoundException("Transferência não encontrada.")
            );
    }

    @Transactional
    public Map<String, Object> criar(TransferCreateRequest request) {

        if (request.produtosJson() == null
            || !request.produtosJson().isArray()
            || request.produtosJson().isEmpty()) {
            throw new IllegalArgumentException(
                "Informe ao menos um produto para transferência."
            );
        }

        List<ObjectNode> produtos = new ArrayList<>();
        List<ObjectNode> linhasEstoque = new ArrayList<>();

        for (JsonNode entrada : request.produtosJson()) {

            String sku = texto(entrada, "sku", "codigo");
            BigDecimal quantidade = decimal(
                entrada, "qtd", "quantidade"
            );

            if (sku.isBlank()) {
                throw new IllegalArgumentException(
                    "Existe um produto sem código/SKU."
                );
            }

            if (quantidade.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException(
                    "Quantidade inválida para o produto " + sku
                );
            }

            Product produto = productRepository
                .findBySkuEcommerce(sku).orElse(null);

            Item itemDireto = itemRepository
                .findByCodigoInterno(sku).orElse(null);

            ObjectNode produtoJson = ((ObjectNode) entrada.deepCopy());
            produtoJson.put("sku", sku);
            produtoJson.put("codigo", sku);
            produtoJson.put("qtd", quantidade);

            String nome = texto(entrada, "nome");
            if (nome.isBlank()) {
                nome = produto != null ? produto.nome
                    : itemDireto != null ? itemDireto.nome : sku;
            }
            produtoJson.put("nome", nome);
            produtos.add(produtoJson);

            List<ObjectNode> expandidas =
                expandirProduto(produto, itemDireto, sku, quantidade);

            linhasEstoque.addAll(expandidas);

            boolean incluirMontagem =
                entrada.path("incluir_montagem").asBoolean(false);

            JsonNode montagem = entrada.path("montagem_selecionada");

            if (incluirMontagem && montagem.isArray()) {
                for (JsonNode linhaMontagem : montagem) {

                    if (!linhaMontagem.path("incluir").asBoolean(false)) {
                        continue;
                    }

                    String codigo = texto(
                        linhaMontagem, "codigo", "codigo_interno"
                    );

                    Item itemMontagem = itemRepository
                        .findByCodigoInterno(codigo)
                        .orElseThrow(() ->
                            new EntityNotFoundException(
                                "Item de montagem não encontrado: " + codigo
                            )
                        );

                    BigDecimal qtdMontagem = decimal(
                        linhaMontagem, "qtd", "quantidade"
                    );

                    if (qtdMontagem.compareTo(BigDecimal.ZERO) <= 0) {
                        throw new IllegalArgumentException(
                            "Quantidade inválida na montagem: " + codigo
                        );
                    }

                    linhasEstoque.add(
                        criarLinha(itemMontagem, qtdMontagem, "montagem")
                    );
                }
            }
        }

        List<ObjectNode> consolidadas = consolidar(linhasEstoque);

        if (consolidadas.isEmpty()) {
            throw new IllegalArgumentException(
                "Nenhum item de estoque foi encontrado para a transferência."
            );
        }

        bloquearItens(consolidadas);

        validarDisponibilidade(consolidadas);

        // Reserva: não altera o estoque físico.
        for (ObjectNode linha : consolidadas) {
            Item item = buscarItem(linha.path("item_id").asLong());
            BigDecimal qtd = linha.path("qtd").decimalValue();

            item.quantidadeReservada =
                item.quantidadeReservada.add(qtd);

            itemRepository.save(item);
        }

        String barcode = gerarBarcode("TRF");

        TransferLot lote = new TransferLot();
        lote.barcode = barcode;
        lote.itensJson = mapper.valueToTree(consolidadas);
        lote.produtosJson = mapper.valueToTree(produtos);
        lote.setorDestino = request.setorDestino();
        lote.solicitante = request.solicitante();
        lote.observacao = request.observacao();
        lote.status = "reservado";

        lotRepository.save(lote);

        Map<String, Object> resposta = new LinkedHashMap<>();
        resposta.put("success", true);
        resposta.put("barcode", barcode);
        resposta.put("lotId", lote.id);
        resposta.put("status", lote.status);
        resposta.put("itens", consolidadas);
        resposta.put("produtos", produtos);
        resposta.put("setor_destino", lote.setorDestino);
        resposta.put("solicitante", lote.solicitante);
        resposta.put("observacao", lote.observacao);

        return resposta;
    }

    @Transactional
    public Map<String, Object> confirmar(String barcode) {

        TransferLot lote = lotRepository.findByBarcodeForUpdate(barcode)
            .orElseThrow(() ->
                new EntityNotFoundException("Transferência não encontrada.")
            );

        if ("bipado".equalsIgnoreCase(lote.status)) {
            return Map.of(
                "success", true,
                "idempotent", true,
                "message", "Transferência já confirmada. Nenhuma baixa adicional."
            );
        }

        if ("cancelado".equalsIgnoreCase(lote.status)) {
            throw new IllegalArgumentException("Transferência cancelada.");
        }

        List<ObjectNode> linhas = lerLinhas(lote.itensJson);
        bloquearItens(linhas);

        // Validar todas as reservas antes de alterar qualquer item.
        for (ObjectNode linha : linhas) {
            Item item = buscarItem(linha.path("item_id").asLong());
            BigDecimal qtd = linha.path("qtd").decimalValue();

            if (item.quantidadeReservada.compareTo(qtd) < 0) {
                throw new IllegalStateException(
                    "Reserva insuficiente para " + item.codigoInterno
                );
            }

            if (item.quantidadeEstoque.compareTo(qtd) < 0) {
                throw new IllegalStateException(
                    "Estoque físico insuficiente para " + item.codigoInterno
                );
            }
        }

        LocalDateTime agora = LocalDateTime.now();

        for (ObjectNode linha : linhas) {
            Item item = buscarItem(linha.path("item_id").asLong());
            BigDecimal qtd = linha.path("qtd").decimalValue();

            item.quantidadeEstoque =
                item.quantidadeEstoque.subtract(qtd);

            item.quantidadeReservada =
                item.quantidadeReservada.subtract(qtd);

            item.saidas = item.saidas.add(qtd);
            item.ultimaMovimentacao = agora;

            itemRepository.save(item);
        }

        lote.status = "bipado";
        lote.bipadoAt = agora;
        lotRepository.save(lote);

        Movement movimento = new Movement();
        movimento.tipo = "saida";
        movimento.classe = "Transferencia Interna";
        movimento.origem = "Transferência Interna";
        movimento.barcode = barcode;
        movimento.itensJson = lote.itensJson;
        movimento.setorDestino = lote.setorDestino;
        movimento.solicitante = lote.solicitante;
        movimento.motivo = lote.observacao;
        movimento.referenciaId = lote.id;
        movimento.estornada = false;

        ObjectNode detalhes = mapper.createObjectNode();
        detalhes.set(
            "produtos",
            lote.produtosJson == null
                ? mapper.createArrayNode()
                : lote.produtosJson
        );
        detalhes.set("componentes", lote.itensJson);
        detalhes.put(
            "observacao",
            lote.observacao == null ? "" : lote.observacao
        );
        movimento.detalhes = detalhes;

        movementRepository.save(movimento);

        return Map.of(
            "success", true,
            "barcode", barcode,
            "status", lote.status,
            "itens", linhas
        );
    }

    private List<ObjectNode> expandirProduto(
        Product produto,
        Item itemDireto,
        String sku,
        BigDecimal quantidade
    ) {
        List<ObjectNode> linhas = new ArrayList<>();

        if (produto != null && Boolean.TRUE.equals(produto.composto)) {
            adicionarComponentes(
                linhas, produto.componentesJson, quantidade, "componente"
            );
            return linhas;
        }

        Item item = itemDireto;

        if (item == null && produto != null
            && produto.codigoEstoque != null) {
            item = itemRepository
                .findByCodigoInterno(produto.codigoEstoque)
                .orElse(null);
        }

        if (item == null) {
            throw new EntityNotFoundException(
                "Produto/item não encontrado: " + sku
            );
        }

        linhas.add(criarLinha(item, quantidade, "item"));
        return linhas;
    }

    private void adicionarComponentes(
        List<ObjectNode> destino,
        JsonNode componentes,
        BigDecimal quantidadeProduto,
        String tipo
    ) {
        if (componentes == null || !componentes.isArray()) {
            throw new IllegalArgumentException(
                "Produto composto sem componentes cadastrados."
            );
        }

        for (JsonNode componente : componentes) {
            String codigo = texto(
                componente, "codigo", "codigo_interno"
            );

            if (codigo.isBlank()) {
                continue;
            }

            Item item = itemRepository.findByCodigoInterno(codigo)
                .orElseThrow(() ->
                    new EntityNotFoundException(
                        "Componente não encontrado: " + codigo
                    )
                );

            BigDecimal qtdComponente = decimal(
                componente, "qtd", "quantidade"
            );

            if (qtdComponente.compareTo(BigDecimal.ZERO) <= 0) {
                qtdComponente = BigDecimal.ONE;
            }

            destino.add(
                criarLinha(
                    item,
                    quantidadeProduto.multiply(qtdComponente),
                    tipo
                )
            );
        }
    }

    private ObjectNode criarLinha(
        Item item,
        BigDecimal quantidade,
        String tipo
    ) {
        ObjectNode linha = mapper.createObjectNode();
        linha.put("item_id", item.id);
        linha.put("codigo", item.codigoInterno);
        linha.put("nome", item.nome);
        linha.put("qtd", quantidade);
        linha.put(
            "especificacao",
            item.especificacao == null ? "" : item.especificacao
        );
        linha.put("tipo", tipo);
        return linha;
    }

    private List<ObjectNode> consolidar(List<ObjectNode> linhas) {
        Map<Long, ObjectNode> mapa = new LinkedHashMap<>();

        for (ObjectNode linha : linhas) {
            Long id = linha.path("item_id").asLong();
            ObjectNode existente = mapa.get(id);

            if (existente == null) {
                mapa.put(id, linha.deepCopy());
            } else {
                existente.put(
                    "qtd",
                    existente.path("qtd").decimalValue()
                        .add(linha.path("qtd").decimalValue())
                );
            }
        }

        return new ArrayList<>(mapa.values());
    }

    private void validarDisponibilidade(List<ObjectNode> linhas) {
        for (ObjectNode linha : linhas) {
            Item item = buscarItem(linha.path("item_id").asLong());
            BigDecimal solicitado = linha.path("qtd").decimalValue();

            if (item.getEstoqueDisponivel().compareTo(solicitado) < 0) {
                throw new IllegalArgumentException(
                    "Saldo insuficiente para " + item.codigoInterno
                    + ". Disponível: " + item.getEstoqueDisponivel()
                    + ". Solicitado: " + solicitado
                );
            }
        }
    }

    private void bloquearItens(List<ObjectNode> linhas) {
        if (linhas == null || linhas.isEmpty()) return;

        SortedSet<Long> ids = new TreeSet<>();
        for (ObjectNode linha : linhas) {
            long id = linha.path("item_id").asLong();
            if (id > 0) ids.add(id);
        }

        if (!ids.isEmpty()) {
            itemRepository.findAllByIdForUpdate(ids);
        }
    }

    private Item buscarItem(Long id) {
        return itemRepository.findById(id)
            .orElseThrow(() ->
                new EntityNotFoundException("Item " + id + " não encontrado.")
            );
    }

    private List<ObjectNode> lerLinhas(JsonNode json) {
        List<ObjectNode> linhas = new ArrayList<>();

        if (json != null && json.isArray()) {
            for (JsonNode node : json) {
                if (node instanceof ObjectNode objectNode) {
                    linhas.add(objectNode.deepCopy());
                }
            }
        }

        return linhas;
    }

    private String gerarBarcode(String prefixo) {
        return prefixo + "-"
            + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12).toUpperCase();
    }

    private String texto(JsonNode node, String... campos) {
        for (String campo : campos) {
            JsonNode valor = node.path(campo);
            if (!valor.isMissingNode() && !valor.isNull()) {
                String texto = valor.asText("").trim();
                if (!texto.isBlank()) return texto;
            }
        }
        return "";
    }

    private BigDecimal decimal(JsonNode node, String... campos) {
        for (String campo : campos) {
            JsonNode valor = node.path(campo);
            if (valor.isNumber()) return valor.decimalValue();

            if (!valor.isMissingNode() && !valor.isNull()) {
                try {
                    return new BigDecimal(
                        valor.asText().trim().replace(",", ".")
                    );
                } catch (NumberFormatException ignored) {
                    // Tenta o próximo campo.
                }
            }
        }
        return BigDecimal.ZERO;
    }
}