package br.com.bymed.logistica.sale;

import br.com.bymed.logistica.audit.AuditActions;
import br.com.bymed.logistica.audit.AuditEventPublisher;
import br.com.bymed.logistica.item.Item;
import br.com.bymed.logistica.item.ItemRepository;
import br.com.bymed.logistica.lot.SaleLot;
import br.com.bymed.logistica.lot.SaleLotRepository;
import br.com.bymed.logistica.movement.Movement;
import br.com.bymed.logistica.movement.MovementRepository;
import br.com.bymed.logistica.product.Product;
import br.com.bymed.logistica.product.ProductRepository;
import br.com.bymed.logistica.sale.dto.SaleImportRequest;
import br.com.bymed.logistica.security.CurrentUserContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Implementa as regras de negócio relacionadas a `SaleLot`.
 */
@Service
public class SaleLotService {

    private final SaleLotRepository saleLotRepository;
    private final ItemRepository itemRepository;
    private final ProductRepository productRepository;
    private final MovementRepository movementRepository;
    private final CurrentUserContext currentUserContext;
    private final AuditEventPublisher auditPublisher;
    private final ObjectMapper mapper;

    @PersistenceContext
    private EntityManager entityManager;

    public SaleLotService(
        SaleLotRepository saleLotRepository,
        ItemRepository itemRepository,
        ProductRepository productRepository,
        MovementRepository movementRepository,
        CurrentUserContext currentUserContext,
        AuditEventPublisher auditPublisher,
        ObjectMapper mapper
    ) {
        this.saleLotRepository = saleLotRepository;
        this.itemRepository = itemRepository;
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
        this.currentUserContext = currentUserContext;
        this.auditPublisher = auditPublisher;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<SaleLot> listar() { return saleLotRepository.findAll(); }

    @Transactional(readOnly = true)
    public SaleLot buscarPorBarcode(String barcode) {
        return saleLotRepository.findByBarcode(barcode)
            .orElseThrow(() -> new EntityNotFoundException("Código de barras não encontrado."));
    }

    @Transactional
    public Map<String, Object> importar(SaleImportRequest request) {
        if (request.rows() == null || request.rows().isEmpty()) {
            throw new IllegalArgumentException("Arquivo sem linhas válidas.");
        }
        entityManager.createNativeQuery("SELECT pg_advisory_xact_lock(782341, 1)").getSingleResult();

        Map<String, Object> resultado = new LinkedHashMap<>();
        Map<String, List<JsonNode>> pedidos = new LinkedHashMap<>();
        Map<Long, ObjectNode> linhasEstoque = new LinkedHashMap<>();
        List< Map<String, Object> > naoMapeados = new ArrayList<>();
        List<String> duplicados = new ArrayList<>();
        int ignorados = 0;

        Set<String> pedidosJaImportados = new HashSet<>(saleLotRepository.findAllImportedOrderNumbers());
        Set<String> linhasProcessadas = new HashSet<>();

        Set<String> skusParaResolver = new HashSet<>();
        for (JsonNode row : request.rows()) {
            String situacao = text(row, "situacao", "Situação", "Situacao").toLowerCase(Locale.ROOT);
            if (situacao.contains("cancel") || situacao.contains("exclu")) continue;
            String sku = normalizarSku(text(row, "sku", "SKU", "codigo", "Código (SKU)", "Codigo (SKU)"));
            if (!sku.isBlank()) skusParaResolver.add(sku);
        }
        Map<String, Product> produtosPorSku = new HashMap<>();
        if (!skusParaResolver.isEmpty()) {
            productRepository.findBySkuEcommerceIn(skusParaResolver)
                .forEach(product -> produtosPorSku.put(product.skuEcommerce, product));
        }
        Set<String> codigosParaResolver = new HashSet<>(skusParaResolver);
        for (Product product : produtosPorSku.values()) {
            if (product.codigoEstoque != null && !product.codigoEstoque.isBlank()) codigosParaResolver.add(product.codigoEstoque);
            collectComponentCodes(codigosParaResolver, product.componentesJson);
            collectComponentCodes(codigosParaResolver, product.montagemJson);
        }
        Map<String, Item> itensPorCodigo = new HashMap<>();
        if (!codigosParaResolver.isEmpty()) {
            itemRepository.findByCodigoInternoIn(codigosParaResolver)
                .forEach(item -> itensPorCodigo.put(item.codigoInterno, item));
        }

        for (JsonNode row : request.rows()) {
            String situacao = text(row, "situacao", "Situação", "Situacao").toLowerCase(Locale.ROOT);
            if (situacao.contains("cancel") || situacao.contains("exclu")) { ignorados++; continue; }

            String pedido = text(row, "pedido", "Pedido", "numero_pedido");
            if (pedido.isBlank()) pedido = extrairPedido(text(row, "observacoes", "Observações", "Observacoes"));
            if (pedido.isBlank()) pedido = "(sem-pedido)";

            String sku = normalizarSku(text(row, "sku", "SKU", "codigo", "Código (SKU)", "Codigo (SKU)"));
            if (sku.isBlank()) { ignorados++; continue; }

            BigDecimal quantidade = decimal(row, "quantidade", "Quantidade");
            if (quantidade.compareTo(BigDecimal.ZERO) <= 0) quantidade = BigDecimal.ONE;

            String linhaKey = pedido + "|" + sku + "|" + quantidade + "|" + text(row, "produto", "Descrição", "Descricao");
            if (!linhasProcessadas.add(linhaKey)) { ignorados++; continue; }

            if (!"(sem-pedido)".equals(pedido) && pedidosJaImportados.contains(pedido)) {
                if (!duplicados.contains(pedido)) duplicados.add(pedido);
                ignorados++;
                continue;
            }

            List<ObjectNode> expandidas = expandirProduto(sku, quantidade, true, produtosPorSku, itensPorCodigo);
            if (expandidas.isEmpty()) {
                Map<String, Object> erro = new LinkedHashMap<>();
                erro.put("sku", sku);
                erro.put("pedido", pedido);
                erro.put("produto", text(row, "produto", "Descrição"));
                erro.put("motivo", "SKU sem vínculo válido com item ou produto.");
                naoMapeados.add(erro);
                continue;
            }

            List<JsonNode> linhasPedido = pedidos.computeIfAbsent(pedido, key -> new ArrayList<>());
            ObjectNode linhaPedido = mapper.createObjectNode();
            linhaPedido.put("sku", sku);
            linhaPedido.put("qtd", quantidade);
            linhaPedido.put("produto", text(row, "produto", "Descrição", "Descricao"));
            linhaPedido.set("linhas", mapper.valueToTree(expandidas));
            linhaPedido.put("uf", text(row, "uf", "UF"));
            linhaPedido.put("cidade", text(row, "cidade", "Cidade"));
            linhaPedido.put("cliente", text(row, "cliente", "Cliente", "Nome"));

            BigDecimal frete = decimal(row, "frete", "Frete proporcional", "Frete");
            BigDecimal desconto = decimal(row, "desconto", "Desconto proporcional", "Desconto");
            BigDecimal valorBruto = decimal(row, "valor_bruto", "Valor", "valor", "Valor do produto", "Valor Total", "Total do item");
            BigDecimal valorLiquido = valorBruto.subtract(desconto);
            if (valorLiquido.compareTo(BigDecimal.ZERO) < 0) valorLiquido = BigDecimal.ZERO;

            String modalidade = text(row, "modalidade", "Modalidade", "servico", "Serviço", "Forma de envio", "forma_envio", "Transportadora");
            if (modalidade.isBlank()) modalidade = frete.compareTo(BigDecimal.ZERO) <= 0 ? "Frete grátis" : "Outros";
            linhaPedido.put("modalidade", modalidade);
            linhaPedido.put("frete", frete);
            linhaPedido.put("desconto", desconto);
            linhaPedido.put("valor_bruto", valorBruto);
            linhaPedido.put("valor", valorLiquido);
            linhasPedido.add(linhaPedido);

            for (ObjectNode linha : expandidas) {
                Long itemId = linha.path("item_id").asLong();
                BigDecimal qtd = linha.path("qtd").decimalValue();
                ObjectNode existente = linhasEstoque.get(itemId);
                if (existente == null) linhasEstoque.put(itemId, linha.deepCopy());
                else existente.put("qtd", existente.path("qtd").decimalValue().add(qtd));
            }
        }

        if (linhasEstoque.isEmpty()) {
            resultado.put("success", false);
            resultado.put("duplicados", duplicados);
            resultado.put("unmapped", naoMapeados);
            resultado.put("skipped", ignorados);
            resultado.put("error", "Nenhum produto válido pôde ser importado.");
            return resultado;
        }

        List<ObjectNode> linhasFinais = new ArrayList<>(linhasEstoque.values());
        bloquearItens(linhasFinais.stream().map(linha -> linha.path("item_id").asLong()).toList());
        validarDisponibilidade(linhasFinais);

        for (ObjectNode linha : linhasFinais) {
            Item item = itemRepository.findById(linha.path("item_id").asLong()).orElseThrow();
            item.quantidadeReservada = item.quantidadeReservada.add(linha.path("qtd").decimalValue());
            itemRepository.save(item);
        }

        String barcode = gerarBarcode();
        ObjectNode pedidosJson = mapper.createObjectNode();
        ObjectNode pedidosMeta = mapper.createObjectNode();

        pedidos.forEach((pedido, linhas) -> {
            pedidosJson.set(pedido, mapper.valueToTree(linhas));
            BigDecimal totalValor = BigDecimal.ZERO;
            BigDecimal totalFrete = BigDecimal.ZERO;
            for (JsonNode linha : linhas) {
                totalValor = totalValor.add(linha.path("valor").decimalValue());
                totalFrete = totalFrete.add(linha.path("frete").decimalValue());
            }
            ObjectNode meta = mapper.createObjectNode();
            meta.put("valor", totalValor);
            meta.put("frete", totalFrete);
            if (!linhas.isEmpty()) {
                JsonNode primeira = linhas.get(0);
                meta.put("uf", primeira.path("uf").asText(""));
                meta.put("cidade", primeira.path("cidade").asText(""));
                meta.put("cliente", primeira.path("cliente").asText(""));
                meta.put("modalidade", primeira.path("modalidade").asText(totalFrete.compareTo(BigDecimal.ZERO) <= 0 ? "Frete grátis" : "Outros"));
            }
            pedidosMeta.set(pedido, meta);
        });

        SaleLot lote = new SaleLot();
        lote.barcode = barcode;
        lote.pedidosJson = pedidosJson;
        lote.pedidosMeta = pedidosMeta;
        lote.itensJson = mapper.valueToTree(linhasFinais);
        lote.status = "reservado";
        lote.createdAt = LocalDateTime.now();
        lote.createdBy = currentUserContext.currentUserIdOrNull();
        saleLotRepository.save(lote);

        auditPublisher.publicar(AuditActions.SALE_IMPORTED, Map.of("lotId", lote.id, "barcode", barcode, "pedidos", pedidos.size()));

        resultado.put("success", true);
        resultado.put("barcode", barcode);
        resultado.put("lotId", lote.id);
        resultado.put("itens", linhasFinais);
        resultado.put("pedidos", new ArrayList<>(pedidos.keySet()));
        resultado.put("unmapped", naoMapeados);
        resultado.put("duplicados", duplicados);
        resultado.put("skipped", ignorados);
        return resultado;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> visualizarBipagem(String barcode) {
        SaleLot lote = buscarPorBarcode(barcode);
        if ("bipado".equalsIgnoreCase(lote.status)) {
            return Map.of("success", true, "idempotent", true, "message", "Lote já bipado anteriormente.");
        }
        if ("cancelado".equalsIgnoreCase(lote.status)) throw new IllegalArgumentException("Lote cancelado.");

        List<JsonNode> base = new ArrayList<>();
        List<JsonNode> montagem = new ArrayList<>();
        if (lote.itensJson != null && lote.itensJson.isArray()) {
            for (JsonNode linha : lote.itensJson) {
                if ("montagem".equalsIgnoreCase(linha.path("tipo").asText())) montagem.add(linha);
                else base.add(linha);
            }
        }

        List< Map<String, Object> > montagemDisponivel = itemRepository.findByAtivoTrue().stream()
            .filter(item -> "montagem".equalsIgnoreCase(item.especificacao))
            .map(item -> {
                Map<String, Object> dados = new LinkedHashMap<>();
                dados.put("item_id", item.id);
                dados.put("codigo", item.codigoInterno);
                dados.put("nome", item.nome);
                dados.put("disponivel", item.getEstoqueDisponivel());
                return dados;
            }).toList();

        Map<String, Object> resposta = new LinkedHashMap<>();
        resposta.put("success", true);
        resposta.put("barcode", lote.barcode);
        resposta.put("lotId", lote.id);
        resposta.put("status", lote.status);
        resposta.put("base", base);
        resposta.put("montagem", montagem);
        resposta.put("montagemDisponiveis", montagemDisponivel);
        return resposta;
    }

    @Transactional
    public Map<String, Object> confirmarBipagem(String barcode, JsonNode montagemAjustada) {
        SaleLot lote = saleLotRepository.findByBarcodeForUpdate(barcode)
            .orElseThrow(() -> new EntityNotFoundException("Código de barras não encontrado."));

        if ("bipado".equalsIgnoreCase(lote.status)) {
            return Map.of("success", true, "idempotent", true, "message", "Código já bipado. Nenhuma baixa adicional.");
        }
        if ("cancelado".equalsIgnoreCase(lote.status)) throw new IllegalArgumentException("Lote cancelado.");

        Set<Long> idsParaBloquear = new TreeSet<>();
        if (lote.itensJson != null && lote.itensJson.isArray()) {
            for (JsonNode linha : lote.itensJson) {
                if (linha.hasNonNull("item_id")) idsParaBloquear.add(linha.path("item_id").asLong());
            }
        }
        if (montagemAjustada != null && montagemAjustada.isArray()) {
            for (JsonNode linha : montagemAjustada) {
                if (linha.hasNonNull("item_id")) idsParaBloquear.add(linha.path("item_id").asLong());
                else {
                    String codigo = text(linha, "codigo", "codigo_interno");
                    if (!codigo.isBlank()) itemRepository.findByCodigoInterno(codigo).ifPresent(item -> idsParaBloquear.add(item.id));
                }
            }
        }
        bloquearItens(idsParaBloquear);

        List<ObjectNode> base = new ArrayList<>();
        List<ObjectNode> montagemAntes = new ArrayList<>();
        if (lote.itensJson != null && lote.itensJson.isArray()) {
            for (JsonNode linha : lote.itensJson) {
                ObjectNode copia = (ObjectNode) linha.deepCopy();
                if ("montagem".equalsIgnoreCase(copia.path("tipo").asText())) montagemAntes.add(copia);
                else base.add(copia);
            }
        }

        List<ObjectNode> montagemDepois = montagemAntes;
        if (montagemAjustada != null && !montagemAjustada.isNull()) {
            if (!montagemAjustada.isArray()) throw new IllegalArgumentException("A montagem ajustada deve ser uma lista.");
            montagemDepois = new ArrayList<>();
            for (JsonNode linha : montagemAjustada) {
                BigDecimal qtd = linha.path("qtd").decimalValue();
                if (qtd.compareTo(BigDecimal.ZERO) <= 0) continue;
                Item item = linha.hasNonNull("item_id") ? itemRepository.findById(linha.path("item_id").asLong()).orElse(null) : null;
                if (item == null) {
                    String codigo = text(linha, "codigo", "codigo_interno");
                    item = itemRepository.findByCodigoInterno(codigo)
                        .orElseThrow(() -> new EntityNotFoundException("Item de montagem não encontrado: " + codigo));
                }
                ObjectNode nova = mapper.createObjectNode();
                nova.put("item_id", item.id);
                nova.put("codigo", item.codigoInterno);
                nova.put("nome", item.nome);
                nova.put("qtd", qtd);
                nova.put("especificacao", "montagem");
                nova.put("tipo", "montagem");
                montagemDepois.add(nova);
            }
            montagemDepois = consolidarLinhas(montagemDepois);

            for (ObjectNode linha : montagemAntes) {
                Item item = itemRepository.findById(linha.path("item_id").asLong()).orElseThrow();
                item.quantidadeReservada = item.quantidadeReservada.subtract(linha.path("qtd").decimalValue());
                itemRepository.save(item);
            }
            validarDisponibilidade(montagemDepois);
            for (ObjectNode linha : montagemDepois) {
                Item item = itemRepository.findById(linha.path("item_id").asLong()).orElseThrow();
                item.quantidadeReservada = item.quantidadeReservada.add(linha.path("qtd").decimalValue());
                itemRepository.save(item);
            }
        }

        List<ObjectNode> itensFinais = new ArrayList<>(base);
        itensFinais.addAll(montagemDepois);
        itensFinais = consolidarLinhas(itensFinais);
        validarReservaEEstoque(itensFinais);

        LocalDateTime agora = LocalDateTime.now();
        Long userId = currentUserContext.currentUserIdOrNull();

        for (ObjectNode linha : itensFinais) {
            Item item = itemRepository.findById(linha.path("item_id").asLong()).orElseThrow();
            BigDecimal quantidade = linha.path("qtd").decimalValue();
            item.quantidadeEstoque = item.quantidadeEstoque.subtract(quantidade);
            item.quantidadeReservada = item.quantidadeReservada.subtract(quantidade);
            item.saidas = item.saidas.add(quantidade);
            item.ultimaMovimentacao = agora;
            itemRepository.save(item);
        }

        lote.itensJson = mapper.valueToTree(itensFinais);
        lote.status = "bipado";
        lote.bipadoAt = agora;
        lote.bipadoPor = userId;
        saleLotRepository.save(lote);

        Movement movimento = new Movement();
        movimento.tipo = "saida";
        movimento.classe = "Venda";
        movimento.origem = "Venda byMED";
        movimento.barcode = barcode;
        movimento.pedidosJson = lote.pedidosJson;
        movimento.itensJson = lote.itensJson;
        movimento.referenciaId = lote.id;
        movimento.userId = userId;
        movimento.estornada = false;
        movimento.createdAt = agora;
        ObjectNode detalhes = mapper.createObjectNode();
        detalhes.put("montagem_ajustada", montagemAjustada != null && !montagemAjustada.isNull());
        movimento.detalhes = detalhes;
        movementRepository.save(movimento);

        auditPublisher.publicar(AuditActions.SALE_CONFIRMED, Map.of("barcode", barcode, "lotId", lote.id));
        return Map.of("success", true, "barcode", barcode, "itens", itensFinais);
    }

    @Transactional
    public Map<String, Object> cancelar(String barcode) {
        SaleLot lote = saleLotRepository.findByBarcodeForUpdate(barcode)
            .orElseThrow(() -> new EntityNotFoundException("Código de barras não encontrado."));

        if ("cancelado".equalsIgnoreCase(lote.status)) {
            return Map.of("success", true, "idempotent", true, "message", "Lote já estava cancelado.");
        }
        if ("bipado".equalsIgnoreCase(lote.status)) {
            throw new IllegalStateException("Lote já bipado não pode ser cancelado.");
        }

        Set<Long> ids = new TreeSet<>();
        if (lote.itensJson != null && lote.itensJson.isArray()) {
            for (JsonNode linha : lote.itensJson) {
                if (linha.hasNonNull("item_id")) ids.add(linha.path("item_id").asLong());
            }
        }
        bloquearItens(ids);

        if (lote.itensJson != null && lote.itensJson.isArray()) {
            for (JsonNode linha : lote.itensJson) {
                Item item = itemRepository.findById(linha.path("item_id").asLong()).orElseThrow();
                BigDecimal novaReserva = item.quantidadeReservada.subtract(linha.path("qtd").decimalValue());
                item.quantidadeReservada = novaReserva.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : novaReserva;
                itemRepository.save(item);
            }
        }

        lote.status = "cancelado";
        saleLotRepository.save(lote);
        auditPublisher.publicar(AuditActions.SALE_CANCELLED, Map.of("barcode", barcode, "lotId", lote.id));
        return Map.of("success", true, "barcode", barcode, "status", lote.status);
    }

    private List<ObjectNode> expandirProduto(
        String sku,
        BigDecimal quantidade,
        boolean incluirMontagem,
        Map<String, Product> produtosPorSku,
        Map<String, Item> itensPorCodigo
    ) {
        List<ObjectNode> linhas = new ArrayList<>();
        Product produto = produtosPorSku.get(sku);
        if (produto != null && Boolean.TRUE.equals(produto.composto)) {
            adicionarComponentes(linhas, produto.componentesJson, quantidade, "componente", itensPorCodigo);
            if (incluirMontagem) adicionarComponentes(linhas, produto.montagemJson, quantidade, "montagem", itensPorCodigo);
            return linhas;
        }
        Item item = (produto != null && produto.codigoEstoque != null)
            ? itensPorCodigo.get(produto.codigoEstoque) : null;
        if (item == null) item = itensPorCodigo.get(sku);
        if (item == null && produto != null) {
            List<Item> encontrados = itemRepository.pesquisar(produto.nome);
            if (encontrados.size() == 1) item = encontrados.get(0);
        }
        if (item != null) linhas.add(criarLinha(item, quantidade, "item"));
        return linhas;
    }

    private void adicionarComponentes(List<ObjectNode> destino, JsonNode componentes, BigDecimal quantidadeProduto, String tipo, Map<String, Item> itensPorCodigo) {
        if (componentes == null || !componentes.isArray()) return;
        for (JsonNode componente : componentes) {
            String codigo = text(componente, "codigo", "codigo_interno");
            if (codigo.isBlank()) continue;
            Item item = itensPorCodigo.get(codigo);
            if (item == null) continue;
            BigDecimal qtdComponente = componente.hasNonNull("qtd") ? componente.path("qtd").decimalValue() : BigDecimal.ONE;
            destino.add(criarLinha(item, quantidadeProduto.multiply(qtdComponente), tipo));
        }
    }

    private void collectComponentCodes(Set<String> destination, JsonNode components) {
        if (components == null || !components.isArray()) return;
        for (JsonNode component : components) {
            String code = text(component, "codigo", "codigo_interno");
            if (!code.isBlank()) destination.add(code);
        }
    }

    private ObjectNode criarLinha(Item item, BigDecimal quantidade, String tipo) {
        ObjectNode linha = mapper.createObjectNode();
        linha.put("item_id", item.id);
        linha.put("codigo", item.codigoInterno);
        linha.put("nome", item.nome);
        linha.put("qtd", quantidade);
        linha.put("especificacao", item.especificacao == null ? "" : item.especificacao);
        linha.put("tipo", tipo);
        return linha;
    }

    private void bloquearItens(Collection<Long> ids) {
        if (ids != null && !ids.isEmpty()) itemRepository.findAllByIdForUpdate(new TreeSet<>(ids));
    }

    private void validarDisponibilidade(List<ObjectNode> linhas) {
        for (ObjectNode linha : linhas) {
            Long itemId = linha.path("item_id").asLong();
            Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new EntityNotFoundException("Item " + itemId + " não encontrado."));
            BigDecimal solicitado = linha.path("qtd").decimalValue();
            BigDecimal disponivel = item.getEstoqueDisponivel();
            if (disponivel.compareTo(solicitado) < 0) {
                throw new IllegalArgumentException("Saldo insuficiente para " + item.codigoInterno + ". Disponível: " + disponivel + ". Solicitado: " + solicitado);
            }
        }
    }

    private void validarReservaEEstoque(List<ObjectNode> linhas) {
        for (ObjectNode linha : linhas) {
            Item item = itemRepository.findById(linha.path("item_id").asLong()).orElseThrow();
            BigDecimal qtd = linha.path("qtd").decimalValue();
            if (item.quantidadeReservada.compareTo(qtd) < 0) throw new IllegalStateException("Reserva insuficiente para o item " + item.codigoInterno);
            if (item.quantidadeEstoque.compareTo(qtd) < 0) throw new IllegalStateException("Estoque físico insuficiente para " + item.codigoInterno);
        }
    }

    private List<ObjectNode> consolidarLinhas(List<ObjectNode> linhas) {
        Map<Long, ObjectNode> consolidadas = new LinkedHashMap<>();
        for (ObjectNode linha : linhas) {
            Long id = linha.path("item_id").asLong();
            ObjectNode existente = consolidadas.get(id);
            if (existente == null) consolidadas.put(id, linha.deepCopy());
            else existente.put("qtd", existente.path("qtd").decimalValue().add(linha.path("qtd").decimalValue()));
        }
        return new ArrayList<>(consolidadas.values());
    }

    private String gerarBarcode() {
        return "VENDA-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT);
    }

    private String normalizarSku(String sku) { return sku == null ? "" : sku.trim().toUpperCase(Locale.ROOT); }

    private String extrairPedido(String observacoes) {
        if (observacoes == null) return "";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("N\\s*[º°o]?\\s*Pedido\\s*Loja\\s*:\\s*(\\d+)", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(observacoes);
        if (m.find()) return m.group(1);
        m = java.util.regex.Pattern.compile("Pedido\\s*Loja\\s*:\\s*(\\d+)", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(observacoes);
        return m.find() ? m.group(1) : "";
    }

    private String text(JsonNode node, String... fields) {
        for (String field : fields) {
            JsonNode value = node.get(field);
            if (value != null && !value.isNull()) {
                String result = value.asText("").trim();
                if (!result.isBlank()) return result;
            }
        }
        return "";
    }

    private BigDecimal decimal(JsonNode node, String... fields) {
        String value = text(node, fields);
        if (value.isBlank()) return BigDecimal.ZERO;
        value = value.replace("R$", "").replace(" ", "");
        value = (value.contains(",") && value.contains(".")) ? value.replace(".", "").replace(",", ".") : value.replace(",", ".");
        try { return new BigDecimal(value); } catch (NumberFormatException ex) { return BigDecimal.ZERO; }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> buscarPorPedido(String pedidoNumero) {
        if (pedidoNumero == null || pedidoNumero.isBlank()) {
            throw new IllegalArgumentException("Informe o número do pedido.");
        }
        String num = pedidoNumero.trim();
        List<SaleLot> lotes = saleLotRepository.findByPedidoNumero(num);
        if (lotes.isEmpty()) {
            throw new EntityNotFoundException("Pedido não encontrado nos lotes de venda: " + num);
        }
        SaleLot lote = lotes.get(0);
        JsonNode linhas = lote.pedidosJson != null ? lote.pedidosJson.get(num) : mapper.createArrayNode();
        JsonNode meta = lote.pedidosMeta != null ? lote.pedidosMeta.get(num) : mapper.createObjectNode();
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("pedido_numero", num);
        resp.put("barcode", lote.barcode);
        resp.put("status", lote.status);
        resp.put("produtos", linhas != null ? linhas : mapper.createArrayNode());
        resp.put("meta", meta != null ? meta : mapper.createObjectNode());
        return resp;
    }
}
