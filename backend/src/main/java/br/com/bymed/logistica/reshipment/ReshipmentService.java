package br.com.bymed.logistica.reshipment;

import br.com.bymed.logistica.item.Item;
import br.com.bymed.logistica.item.ItemRepository;
import br.com.bymed.logistica.lot.ReshipmentLot;
import br.com.bymed.logistica.lot.ReshipmentLotRepository;
import br.com.bymed.logistica.movement.Movement;
import br.com.bymed.logistica.movement.MovementRepository;
import br.com.bymed.logistica.product.Product;
import br.com.bymed.logistica.product.ProductRepository;
import br.com.bymed.logistica.reshipment.dto.ReshipmentCreateRequest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class ReshipmentService {

    private final ReshipmentLotRepository lotRepository;
    private final ItemRepository itemRepository;
    private final ProductRepository productRepository;
    private final MovementRepository movementRepository;
    private final ObjectMapper mapper;

    public ReshipmentService(
            ReshipmentLotRepository lotRepository,
            ItemRepository itemRepository,
            ProductRepository productRepository,
            MovementRepository movementRepository,
            ObjectMapper mapper) {
        this.lotRepository = lotRepository;
        this.itemRepository = itemRepository;
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<ReshipmentLot> listar() {
        return lotRepository.findAll();
    }

    @Transactional(readOnly = true)
    public ReshipmentLot buscar(String barcode) {
        return lotRepository.findByBarcode(barcode)
                .orElseThrow(() -> new EntityNotFoundException("Reenvio não encontrado."));
    }

    @Transactional
    public Map<String, Object> criar(ReshipmentCreateRequest request) {

        List<JsonNode> produtos = new ArrayList<>();

        if (request.produtosJson() != null
                && request.produtosJson().isArray()) {
            request.produtosJson().forEach(produtos::add);
        }

        // Compatibilidade com o formulário antigo de um único SKU.
        if (produtos.isEmpty()
                && request.codigo() != null
                && !request.codigo().isBlank()) {
            ObjectNode unico = mapper.createObjectNode();
            unico.put("codigo", request.codigo());
            unico.put("quantidade",
                    request.quantidade() == null
                            ? BigDecimal.ONE
                            : request.quantidade());
            produtos.add(unico);
        }

        if (produtos.isEmpty()
                && request.sku() != null
                && !request.sku().isBlank()) {
            ObjectNode unico = mapper.createObjectNode();
            unico.put("sku", request.sku());
            unico.put("quantidade",
                    request.quantidade() == null
                            ? BigDecimal.ONE
                            : request.quantidade());
            produtos.add(unico);
        }

        if (produtos.isEmpty()) {
            throw new IllegalArgumentException(
                    "Adicione ao menos um produto para reenvio.");
        }

        List<ObjectNode> linhasEstoque = new ArrayList<>();
        List<Map<String, Object>> itensExpedicao = new ArrayList<>();
        List<ObjectNode> produtosNormalizados = new ArrayList<>();

        for (int i = 0; i < produtos.size(); i++) {

            JsonNode produtoJson = produtos.get(i);
            String sku = texto(produtoJson, "sku", "codigo");

            BigDecimal quantidade = decimal(
                    produtoJson, "quantidade", "qtd");

            if (sku.isBlank()) {
                throw new IllegalArgumentException(
                        "Produto sem código/SKU na linha " + (i + 1) + ".");
            }

            if (quantidade.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException(
                        "Quantidade inválida na linha " + (i + 1) + ".");
            }

            Product produto = productRepository
                    .findBySkuEcommerce(sku).orElse(null);

            Item itemDireto = itemRepository
                    .findByCodigoInterno(sku).orElse(null);

            String nome = produto != null ? produto.nome
                    : itemDireto != null ? itemDireto.nome : sku;

            Map<String, Object> expedicao = new LinkedHashMap<>();
            expedicao.put("codigo", sku);
            expedicao.put("nome", nome);
            expedicao.put("qtd", quantidade);
            expedicao.put(
                    "composto",
                    produto != null && Boolean.TRUE.equals(produto.composto));
            expedicao.put(
                    "tipoLinha",
                    produto != null ? "produto" : "item");
            itensExpedicao.add(expedicao);

            ObjectNode normalizado = mapper.createObjectNode();
            normalizado.put("sku", sku);
            normalizado.put("codigo", sku);
            normalizado.put("nome", nome);
            normalizado.put("qtd", quantidade);
            produtosNormalizados.add(normalizado);

            List<ObjectNode> expandidas = expandirProduto(produto, itemDireto, sku, quantidade);

            for (ObjectNode linha : expandidas) {
                // Reenvio não baixa itens classificados como montagem.
                if ("montagem".equalsIgnoreCase(
                        linha.path("tipo").asText())
                        || "montagem".equalsIgnoreCase(
                                linha.path("especificacao").asText())) {
                    continue;
                }

                linhasEstoque.add(linha);
            }
        }

        List<ObjectNode> consolidadas = consolidar(linhasEstoque);

        if (consolidadas.isEmpty()) {
            throw new IllegalArgumentException(
                    "Nenhum item de estoque válido para debitar.");
        }

        bloquearItens(consolidadas);

        validarDisponibilidade(consolidadas);

        // Reserva de estoque. Nenhuma baixa física nesta etapa.
        for (ObjectNode linha : consolidadas) {
            Item item = buscarItem(linha.path("item_id").asLong());
            BigDecimal qtd = linha.path("qtd").decimalValue();

            item.quantidadeReservada = item.quantidadeReservada.add(qtd);

            itemRepository.save(item);
        }

        String barcode = gerarBarcode();

        ReshipmentLot lote = new ReshipmentLot();
        lote.barcode = barcode;
        lote.pedidoNumero = request.pedidoNumero();
        lote.motivo = request.motivo();
        lote.destinatarioNome = request.destinatarioNome();
        lote.destinatarioEndereco = request.destinatarioEndereco();
        lote.produtosJson = mapper.valueToTree(produtosNormalizados);
        lote.itensJson = mapper.valueToTree(consolidadas);
        lote.status = "reservado";

        lotRepository.save(lote);

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("tipo", "reenvio");
        report.put("titulo", "Romaneio: Reenvio");
        report.put("barcode", barcode);
        report.put("barcodes", List.of(barcode));
        report.put("pedido_numero", lote.pedidoNumero);
        report.put("motivo", lote.motivo);
        report.put("destinatario_nome", lote.destinatarioNome);
        report.put("destinatario_endereco", lote.destinatarioEndereco);
        report.put("itensExpedicao", itensExpedicao);
        report.put("itensEstoque", consolidadas);
        report.put(
                "totalItens",
                itensExpedicao.stream()
                        .map(it -> (BigDecimal) it.get("qtd"))
                        .reduce(BigDecimal.ZERO, BigDecimal::add));

        Map<String, Object> resposta = new LinkedHashMap<>();
        resposta.put("success", true);
        resposta.put("id", lote.id);
        resposta.put("barcode", barcode);
        resposta.put("status", lote.status);
        resposta.put("itens", consolidadas);
        resposta.put("report", report);

        return resposta;
    }

    @Transactional
    public Map<String, Object> confirmar(String barcode) {

        if (barcode == null || barcode.isBlank()) {
            throw new IllegalArgumentException(
                    "Informe o código de barras.");
        }

        ReshipmentLot lote = lotRepository.findByBarcodeForUpdate(barcode.trim())
                .orElseThrow(() -> new EntityNotFoundException("Reenvio não encontrado."));

        if ("bipado".equalsIgnoreCase(lote.status)) {
            return Map.of(
                    "success", true,
                    "idempotent", true,
                    "message", "Reenvio já confirmado. Nenhuma baixa adicional.");
        }

        if ("cancelado".equalsIgnoreCase(lote.status)) {
            throw new IllegalArgumentException("Reenvio cancelado.");
        }

        List<ObjectNode> linhas = lerLinhas(lote.itensJson);
        bloquearItens(linhas);

        // Confere todas as reservas antes de efetuar as baixas.
        for (ObjectNode linha : linhas) {
            Item item = buscarItem(linha.path("item_id").asLong());
            BigDecimal qtd = linha.path("qtd").decimalValue();

            if (item.quantidadeReservada.compareTo(qtd) < 0) {
                throw new IllegalStateException(
                        "Reserva insuficiente para " + item.codigoInterno);
            }

            if (item.quantidadeEstoque.compareTo(qtd) < 0) {
                throw new IllegalStateException(
                        "Estoque físico insuficiente para " + item.codigoInterno);
            }
        }

        LocalDateTime agora = LocalDateTime.now();

        for (ObjectNode linha : linhas) {
            Item item = buscarItem(linha.path("item_id").asLong());
            BigDecimal qtd = linha.path("qtd").decimalValue();

            item.quantidadeEstoque = item.quantidadeEstoque.subtract(qtd);

            item.quantidadeReservada = item.quantidadeReservada.subtract(qtd);

            item.saidas = item.saidas.add(qtd);
            item.ultimaMovimentacao = agora;

            itemRepository.save(item);
        }

        lote.status = "bipado";
        lote.bipadoAt = agora;
        lotRepository.save(lote);

        Movement movimento = new Movement();
        movimento.tipo = "saida";
        movimento.classe = "Reenvio";
        movimento.origem = "Reenvio";
        movimento.barcode = barcode;
        movimento.itensJson = lote.itensJson;
        movimento.motivo = lote.motivo;
        movimento.pedidoNumero = lote.pedidoNumero;
        movimento.referenciaId = lote.id;
        movimento.estornada = false;

        ObjectNode detalhes = mapper.createObjectNode();
        detalhes.put("destinatario_nome", lote.destinatarioNome);
        detalhes.put("destinatario_endereco", lote.destinatarioEndereco);
        detalhes.set("produtos", lote.produtosJson);
        detalhes.set("componentes", lote.itensJson);
        movimento.detalhes = detalhes;

        movementRepository.save(movimento);

        return Map.of(
                "success", true,
                "barcode", barcode,
                "status", lote.status,
                "itens", linhas);
    }

    private List<ObjectNode> expandirProduto(
            Product produto,
            Item itemDireto,
            String sku,
            BigDecimal quantidade) {
        List<ObjectNode> linhas = new ArrayList<>();

        if (produto != null && Boolean.TRUE.equals(produto.composto)) {
            adicionarComponentes(
                    linhas, produto.componentesJson, quantidade);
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
                    "Produto/item não encontrado: " + sku);
        }

        linhas.add(criarLinha(item, quantidade, "item"));
        return linhas;
    }

    private void adicionarComponentes(
            List<ObjectNode> destino,
            JsonNode componentes,
            BigDecimal quantidadeProduto) {
        if (componentes == null || !componentes.isArray()) {
            throw new IllegalArgumentException(
                    "Produto composto sem componentes cadastrados.");
        }

        for (JsonNode componente : componentes) {
            String codigo = texto(
                    componente, "codigo", "codigo_interno");

            if (codigo.isBlank())
                continue;

            Item item = itemRepository.findByCodigoInterno(codigo)
                    .orElseThrow(() -> new EntityNotFoundException(
                            "Componente não encontrado: " + codigo));

            BigDecimal qtdComponente = decimal(
                    componente, "qtd", "quantidade");

            if (qtdComponente.compareTo(BigDecimal.ZERO) <= 0) {
                qtdComponente = BigDecimal.ONE;
            }

            destino.add(
                    criarLinha(
                            item,
                            quantidadeProduto.multiply(qtdComponente),
                            "componente"));
        }
    }

    private ObjectNode criarLinha(
            Item item,
            BigDecimal quantidade,
            String tipo) {
        ObjectNode linha = mapper.createObjectNode();
        linha.put("item_id", item.id);
        linha.put("codigo", item.codigoInterno);
        linha.put("nome", item.nome);
        linha.put("qtd", quantidade);
        linha.put(
                "especificacao",
                item.especificacao == null ? "" : item.especificacao);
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
                                .add(linha.path("qtd").decimalValue()));
            }
        }

        return new ArrayList<>(mapa.values());
    }

    private void validarDisponibilidade(List<ObjectNode> linhas) {
        for (ObjectNode linha : linhas) {
            Item item = buscarItem(linha.path("item_id").asLong());
            BigDecimal qtd = linha.path("qtd").decimalValue();

            if (item.getEstoqueDisponivel().compareTo(qtd) < 0) {
                throw new IllegalArgumentException(
                        "Saldo insuficiente para " + item.codigoInterno
                                + ". Disponível: " + item.getEstoqueDisponivel()
                                + ". Solicitado: " + qtd);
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
                .orElseThrow(() -> new EntityNotFoundException(
                        "Item " + id + " não encontrado."));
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

    private String gerarBarcode() {
        return "REENV-"
                + UUID.randomUUID().toString()
                        .replace("-", "").substring(0, 10).toUpperCase();
    }

    private String texto(JsonNode node, String... campos) {
        for (String campo : campos) {
            JsonNode valor = node.path(campo);
            if (!valor.isMissingNode() && !valor.isNull()) {
                String texto = valor.asText("").trim();
                if (!texto.isBlank())
                    return texto;
            }
        }
        return "";
    }

    private BigDecimal decimal(JsonNode node, String... campos) {
        for (String campo : campos) {
            JsonNode valor = node.path(campo);

            if (valor.isNumber()) {
                return valor.decimalValue();
            }

            if (!valor.isMissingNode() && !valor.isNull()) {
                try {
                    return new BigDecimal(
                            valor.asText().trim().replace(",", "."));
                } catch (NumberFormatException ignored) {
                    // Tenta o próximo campo.
                }
            }
        }
        return BigDecimal.ZERO;
    }
}