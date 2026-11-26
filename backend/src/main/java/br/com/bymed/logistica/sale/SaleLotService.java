
package br.com.bymed.logistica.sale;
import br.com.bymed.logistica.lot.SaleLot;
import br.com.bymed.logistica.lot.SaleLotRepository;

import br.com.bymed.logistica.item.Item;
import br.com.bymed.logistica.item.ItemRepository;
import br.com.bymed.logistica.product.Product;
import br.com.bymed.logistica.product.ProductRepository;
import br.com.bymed.logistica.movement.Movement;
import br.com.bymed.logistica.movement.MovementRepository;
import br.com.bymed.logistica.sale.dto.SaleImportRequest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class SaleLotService {

    private final SaleLotRepository saleLotRepository;
    private final ItemRepository itemRepository;
    private final ProductRepository productRepository;
    private final MovementRepository movementRepository;
    private final ObjectMapper mapper;

    @PersistenceContext
    private EntityManager entityManager;

    public SaleLotService(
        SaleLotRepository saleLotRepository,
        ItemRepository itemRepository,
        ProductRepository productRepository,
        MovementRepository movementRepository,
        ObjectMapper mapper
    ) {
        this.saleLotRepository = saleLotRepository;
        this.itemRepository = itemRepository;
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<SaleLot> listar() {
        return saleLotRepository.findAll();
    }

    @Transactional(readOnly = true)
    public SaleLot buscarPorBarcode(String barcode) {
        return saleLotRepository.findByBarcode(barcode)
            .orElseThrow(() ->
                new EntityNotFoundException("Código de barras não encontrado.")
            );
    }

    @Transactional
    public Map<String, Object> importar(SaleImportRequest request) {

        if (request.rows() == null || request.rows().isEmpty()) {
            throw new IllegalArgumentException("Arquivo sem linhas válidas.");
        }

        // Serializa importações para evitar pedidos duplicados simultâneos.
        entityManager.createNativeQuery(
            "SELECT pg_advisory_xact_lock(782341, 1)"
        ).getSingleResult();

        Map<String, Object> resultado = new LinkedHashMap<>();
        Map<String, List<JsonNode>> pedidos = new LinkedHashMap<>();
        Map<Long, ObjectNode> linhasEstoque = new LinkedHashMap<>();

        List<Map<String, Object>> naoMapeados = new ArrayList<>();
        List<String> duplicados = new ArrayList<>();

        int ignorados = 0;

        Set<String> pedidosJaImportados = new HashSet<>();

        for (SaleLot lote : saleLotRepository.findAll()) {
            if ("cancelado".equalsIgnoreCase(lote.status)) {
                continue;
            }

            JsonNode pedidosJson = lote.pedidosJson;

            if (pedidosJson != null && pedidosJson.isObject()) {
                pedidosJson.fieldNames().forEachRemaining(
                    pedidosJaImportados::add
                );
            }
        }

        Set<String> linhasProcessadas = new HashSet<>();

        for (JsonNode row : request.rows()) {

            String situacao = text(row, "situacao", "Situação", "Situacao")
                .toLowerCase();

            if (situacao.contains("cancel") || situacao.contains("exclu")) {
                ignorados++;
                continue;
            }

            String pedido = text(
                row, "pedido", "Pedido", "numero_pedido"
            );

            if (pedido.isBlank()) {
                pedido = extrairPedido(
                    text(row, "observacoes", "Observações", "Observacoes")
                );
            }

            if (pedido.isBlank()) {
                pedido = "(sem-pedido)";
            }

            String sku = normalizarSku(
                text(row, "sku", "SKU", "codigo", "Código (SKU)", "Codigo (SKU)")
            );

            if (sku.isBlank()) {
                ignorados++;
                continue;
            }

            BigDecimal quantidade = decimal(
                row, "quantidade", "Quantidade"
            );

            if (quantidade.compareTo(BigDecimal.ZERO) <= 0) {
                quantidade = BigDecimal.ONE;
            }

            String linhaKey = pedido + "|" + sku + "|" + quantidade
                + "|" + text(row, "produto", "Descrição", "Descricao");

            if (!linhasProcessadas.add(linhaKey)) {
                ignorados++;
                continue;
            }

            if (!"(sem-pedido)".equals(pedido)
                && pedidosJaImportados.contains(pedido)) {

                if (!duplicados.contains(pedido)) {
                    duplicados.add(pedido);
                }

                ignorados++;
                continue;
            }

            List<ObjectNode> expandidas = expandirProduto(
                sku, quantidade, true
            );

            if (expandidas.isEmpty()) {
                Map<String, Object> erro = new LinkedHashMap<>();
                erro.put("sku", sku);
                erro.put("pedido", pedido);
                erro.put("produto", text(row, "produto", "Descrição"));
                erro.put("motivo", "SKU sem vínculo válido com item ou produto.");

                naoMapeados.add(erro);
                continue;
            }

            List<JsonNode> linhasPedido = pedidos.computeIfAbsent(
                pedido, key -> new ArrayList<>()
            );

            ObjectNode linhaPedido = mapper.createObjectNode();
            linhaPedido.put("sku", sku);
            linhaPedido.put("qtd", quantidade);
            linhaPedido.put(
                "produto", text(row, "produto", "Descrição", "Descricao")
            );
            linhaPedido.set(
                "linhas", mapper.valueToTree(expandidas)
            );

            linhaPedido.put("uf", text(row, "uf", "UF"));
            linhaPedido.put("cidade", text(row, "cidade", "Cidade"));
            linhaPedido.put("cliente", text(row, "cliente", "Cliente", "Nome"));

            BigDecimal frete = decimal(
                row, "frete", "Frete proporcional", "Frete"
            );

            BigDecimal desconto = decimal(
                row, "desconto", "Desconto proporcional", "Desconto"
            );

            BigDecimal valorBruto = decimal(
                row,
                "valor_bruto",
                "Valor",
                "valor",
                "Valor do produto",
                "Valor Total",
                "Total do item"
            );

            BigDecimal valorLiquido = valorBruto.subtract(desconto);

            if (valorLiquido.compareTo(BigDecimal.ZERO) < 0) {
                valorLiquido = BigDecimal.ZERO;
            }

            linhaPedido.put("frete", frete);
            linhaPedido.put("desconto", desconto);
            linhaPedido.put("valor_bruto", valorBruto);
            linhaPedido.put("valor", valorLiquido);

            linhasPedido.add(linhaPedido);

            for (ObjectNode linha : expandidas) {
                Long itemId = linha.path("item_id").asLong();
                BigDecimal qtd = linha.path("qtd").decimalValue();

                ObjectNode existente = linhasEstoque.get(itemId);

                if (existente == null) {
                    linhasEstoque.put(itemId, linha.deepCopy());
                } else {
                    BigDecimal total = existente.path("qtd").decimalValue()
                        .add(qtd);

                    existente.put("qtd", total);
                }
            }
        }

        if (linhasEstoque.isEmpty()) {
            resultado.put("success", false);
            resultado.put("duplicados", duplicados);
            resultado.put("unmapped", naoMapeados);
            resultado.put("skipped", ignorados);
            resultado.put(
                "error",
                "Nenhum produto válido pôde ser importado."
            );
            return resultado;
        }

        List<ObjectNode> linhasFinais = new ArrayList<>(
            linhasEstoque.values()
        );

        // Bloqueia todos os itens em ordem determinística antes de validar.
        bloquearItens(linhasFinais.stream()
            .map(linha -> linha.path("item_id").asLong())
            .toList());

        // Validação integral antes de reservar qualquer quantidade.
        for (ObjectNode linha : linhasFinais) {

            Long itemId = linha.path("item_id").asLong();

            Item item = itemRepository.findById(itemId)
                .orElseThrow(() ->
                    new EntityNotFoundException(
                        "Item " + itemId + " não encontrado."
                    )
                );

            BigDecimal solicitado = linha.path("qtd").decimalValue();

            BigDecimal disponivel = item.getEstoqueDisponivel();

            if (disponivel.compareTo(solicitado) < 0) {
                throw new IllegalArgumentException(
                    "Saldo insuficiente para " + item.codigoInterno
                    + ". Disponível: " + disponivel
                    + ". Solicitado: " + solicitado
                );
            }
        }

        // Reserva de estoque.
        for (ObjectNode linha : linhasFinais) {

            Item item = itemRepository.findById(
                linha.path("item_id").asLong()
            ).orElseThrow();

            item.quantidadeReservada =
                item.quantidadeReservada.add(
                    linha.path("qtd").decimalValue()
                );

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
                totalValor = totalValor.add(
                    linha.path("valor").decimalValue()
                );

                totalFrete = totalFrete.add(
                    linha.path("frete").decimalValue()
                );
            }

            ObjectNode meta = mapper.createObjectNode();
            meta.put("valor", totalValor);
            meta.put("frete", totalFrete);

            if (!linhas.isEmpty()) {
                JsonNode primeira = linhas.get(0);
                meta.put("uf", primeira.path("uf").asText(""));
                meta.put("cidade", primeira.path("cidade").asText(""));
                meta.put("cliente", primeira.path("cliente").asText(""));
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

        saleLotRepository.save(lote);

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
            return Map.of(
                "success", true,
                "idempotent", true,
                "message", "Lote já bipado anteriormente."
            );
        }

        if ("cancelado".equalsIgnoreCase(lote.status)) {
            throw new IllegalArgumentException("Lote cancelado.");
        }

        List<JsonNode> base = new ArrayList<>();
        List<JsonNode> montagem = new ArrayList<>();

        if (lote.itensJson != null && lote.itensJson.isArray()) {
            for (JsonNode linha : lote.itensJson) {
                if ("montagem".equalsIgnoreCase(
                    linha.path("tipo").asText()
                )) {
                    montagem.add(linha);
                } else {
                    base.add(linha);
                }
            }
        }

        List<Map<String, Object>> montagemDisponivel =
            itemRepository.findByAtivoTrue().stream()
                .filter(item ->
                    "montagem".equalsIgnoreCase(item.especificacao)
                )
                .map(item -> {
                    Map<String, Object> dados = new LinkedHashMap<>();
                    dados.put("item_id", item.id);
                    dados.put("codigo", item.codigoInterno);
                    dados.put("nome", item.nome);
                    dados.put("disponivel", item.getEstoqueDisponivel());
                    return dados;
                })
                .toList();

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
    public Map<String, Object> confirmarBipagem(
        String barcode,
        JsonNode montagemAjustada
    ) {

        SaleLot lote = saleLotRepository.findByBarcodeForUpdate(barcode)
            .orElseThrow(() ->
                new EntityNotFoundException(
                    "Código de barras não encontrado."
                )
            );

        if ("bipado".equalsIgnoreCase(lote.status)) {
            return Map.of(
                "success", true,
                "idempotent", true,
                "message", "Código já bipado. Nenhuma baixa adicional."
            );
        }

        if ("cancelado".equalsIgnoreCase(lote.status)) {
            throw new IllegalArgumentException("Lote cancelado.");
        }

        // Bloqueia os itens já reservados e os itens da montagem solicitada.
        Set<Long> idsParaBloquear = new TreeSet<>();

        if (lote.itensJson != null && lote.itensJson.isArray()) {
            for (JsonNode linha : lote.itensJson) {
                if (linha.hasNonNull("item_id")) {
                    idsParaBloquear.add(linha.path("item_id").asLong());
                }
            }
        }

        if (montagemAjustada != null && montagemAjustada.isArray()) {
            for (JsonNode linha : montagemAjustada) {
                if (linha.hasNonNull("item_id")) {
                    idsParaBloquear.add(linha.path("item_id").asLong());
                } else {
                    String codigo = text(linha, "codigo", "codigo_interno");
                    if (!codigo.isBlank()) {
                        itemRepository.findByCodigoInterno(codigo)
                            .ifPresent(item -> idsParaBloquear.add(item.id));
                    }
                }
            }
        }

        bloquearItens(idsParaBloquear);

        List<ObjectNode> base = new ArrayList<>();
        List<ObjectNode> montagemAntes = new ArrayList<>();

        if (lote.itensJson != null && lote.itensJson.isArray()) {
            for (JsonNode linha : lote.itensJson) {
                ObjectNode copia = (ObjectNode) linha.deepCopy();

                if ("montagem".equalsIgnoreCase(
                    copia.path("tipo").asText()
                )) {
                    montagemAntes.add(copia);
                } else {
                    base.add(copia);
                }
            }
        }

        List<ObjectNode> montagemDepois = montagemAntes;

        if (montagemAjustada != null && !montagemAjustada.isNull()) {

            if (!montagemAjustada.isArray()) {
                throw new IllegalArgumentException(
                    "A montagem ajustada deve ser uma lista."
                );
            }

            montagemDepois = new ArrayList<>();

            for (JsonNode linha : montagemAjustada) {

                BigDecimal qtd = linha.path("qtd").decimalValue();

                if (qtd.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                Item item = null;

                if (linha.hasNonNull("item_id")) {
                    item = itemRepository.findById(
                        linha.path("item_id").asLong()
                    ).orElse(null);
                }

                if (item == null) {
                    String codigo = text(
                        linha, "codigo", "codigo_interno"
                    );

                    item = itemRepository.findByCodigoInterno(codigo)
                        .orElseThrow(() ->
                            new EntityNotFoundException(
                                "Item de montagem não encontrado: " + codigo
                            )
                        );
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

            // Retira a reserva anterior da montagem.
            for (ObjectNode linha : montagemAntes) {
                Item item = itemRepository.findById(
                    linha.path("item_id").asLong()
                ).orElseThrow();

                item.quantidadeReservada =
                    item.quantidadeReservada.subtract(
                        linha.path("qtd").decimalValue()
                    );

                itemRepository.save(item);
            }

            // Confere se a nova montagem pode ser reservada.
            validarDisponibilidade(montagemDepois);

            for (ObjectNode linha : montagemDepois) {
                Item item = itemRepository.findById(
                    linha.path("item_id").asLong()
                ).orElseThrow();

                item.quantidadeReservada =
                    item.quantidadeReservada.add(
                        linha.path("qtd").decimalValue()
                    );

                itemRepository.save(item);
            }
        }

        List<ObjectNode> itensFinais = new ArrayList<>(base);
        itensFinais.addAll(montagemDepois);

        // Consolida IDs repetidos para validar e baixar a quantidade total.
        itensFinais = consolidarLinhas(itensFinais);

        // Valida tudo antes de iniciar as baixas.
        validarReservaEEstoque(itensFinais);

        for (ObjectNode linha : itensFinais) {

            Item item = itemRepository.findById(
                linha.path("item_id").asLong()
            ).orElseThrow();

            BigDecimal quantidade = linha.path("qtd").decimalValue();

            item.quantidadeEstoque =
                item.quantidadeEstoque.subtract(quantidade);

            item.quantidadeReservada =
                item.quantidadeReservada.subtract(quantidade);

            item.saidas = item.saidas.add(quantidade);
            item.ultimaMovimentacao = LocalDateTime.now();

            itemRepository.save(item);
        }

        lote.itensJson = mapper.valueToTree(itensFinais);
        lote.status = "bipado";
        lote.bipadoAt = LocalDateTime.now();

        saleLotRepository.save(lote);

        Movement movimento = new Movement();
        movimento.tipo = "saida";
        movimento.classe = "Venda";
        movimento.origem = "Venda byMED";
        movimento.barcode = barcode;
        movimento.pedidosJson = lote.pedidosJson;
        movimento.itensJson = lote.itensJson;
        movimento.referenciaId = lote.id;
        movimento.estornada = false;
        movimento.createdAt = LocalDateTime.now();

        ObjectNode detalhes = mapper.createObjectNode();
        detalhes.put(
            "montagem_ajustada",
            montagemAjustada != null && !montagemAjustada.isNull()
        );

        movimento.detalhes = detalhes;

        movementRepository.save(movimento);

        return Map.of(
            "success", true,
            "barcode", barcode,
            "itens", itensFinais
        );
    }

    private List<ObjectNode> expandirProduto(
        String sku,
        BigDecimal quantidade,
        boolean incluirMontagem
    ) {

        List<ObjectNode> linhas = new ArrayList<>();

        Product produto = productRepository.findBySkuEcommerce(sku)
            .orElse(null);

        if (produto != null && Boolean.TRUE.equals(produto.composto)) {

            adicionarComponentes(
                linhas, produto.componentesJson, quantidade, "componente"
            );

            if (incluirMontagem) {
                adicionarComponentes(
                    linhas, produto.montagemJson, quantidade, "montagem"
                );
            }

            return linhas;
        }

        Item item = null;

        if (produto != null && produto.codigoEstoque != null) {
            item = itemRepository.findByCodigoInterno(
                produto.codigoEstoque
            ).orElse(null);
        }

        if (item == null) {
            item = itemRepository.findByCodigoInterno(sku).orElse(null);
        }

        if (item == null && produto != null) {
            List<Item> encontrados = itemRepository
                .pesquisar(produto.nome);

            if (encontrados.size() == 1) {
                item = encontrados.get(0);
            }
        }

        if (item != null) {
            linhas.add(criarLinha(item, quantidade, "item"));
        }

        return linhas;
    }

    private void adicionarComponentes(
        List<ObjectNode> destino,
        JsonNode componentes,
        BigDecimal quantidadeProduto,
        String tipo
    ) {

        if (componentes == null || !componentes.isArray()) {
            return;
        }

        for (JsonNode componente : componentes) {

            String codigo = text(
                componente, "codigo", "codigo_interno"
            );

            if (codigo.isBlank()) {
                continue;
            }

            Item item = itemRepository.findByCodigoInterno(codigo)
                .orElse(null);

            if (item == null) {
                continue;
            }

            BigDecimal qtdComponente = componente.hasNonNull("qtd")
                ? componente.path("qtd").decimalValue()
                : BigDecimal.ONE;

            BigDecimal quantidadeFinal =
                quantidadeProduto.multiply(qtdComponente);

            destino.add(criarLinha(item, quantidadeFinal, tipo));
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
        linha.put("especificacao",
            item.especificacao == null ? "" : item.especificacao);
        linha.put("tipo", tipo);

        return linha;
    }

    private void bloquearItens(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }

        // A consulta ordena os IDs para reduzir a possibilidade de deadlock.
        itemRepository.findAllByIdForUpdate(new TreeSet<>(ids));
    }

    private void validarDisponibilidade(List<ObjectNode> linhas) {

        for (ObjectNode linha : linhas) {

            Item item = itemRepository.findById(
                linha.path("item_id").asLong()
            ).orElseThrow();

            BigDecimal solicitado = linha.path("qtd").decimalValue();
            BigDecimal disponivel = item.getEstoqueDisponivel();

            if (disponivel.compareTo(solicitado) < 0) {
                throw new IllegalArgumentException(
                    "Saldo insuficiente para " + item.codigoInterno
                    + ". Disponível: " + disponivel
                    + ". Solicitado: " + solicitado
                );
            }
        }
    }

    private void validarReservaEEstoque(List<ObjectNode> linhas) {

        for (ObjectNode linha : linhas) {

            Item item = itemRepository.findById(
                linha.path("item_id").asLong()
            ).orElseThrow();

            BigDecimal qtd = linha.path("qtd").decimalValue();

            if (item.quantidadeReservada.compareTo(qtd) < 0) {
                throw new IllegalStateException(
                    "Reserva insuficiente para o item " + item.codigoInterno
                );
            }

            if (item.quantidadeEstoque.compareTo(qtd) < 0) {
                throw new IllegalStateException(
                    "Estoque físico insuficiente para " + item.codigoInterno
                );
            }
        }
    }

    private List<ObjectNode> consolidarLinhas(
        List<ObjectNode> linhas
    ) {

        Map<Long, ObjectNode> consolidadas = new LinkedHashMap<>();

        for (ObjectNode linha : linhas) {

            Long id = linha.path("item_id").asLong();

            ObjectNode existente = consolidadas.get(id);

            if (existente == null) {
                consolidadas.put(id, linha.deepCopy());
            } else {
                existente.put(
                    "qtd",
                    existente.path("qtd").decimalValue()
                        .add(linha.path("qtd").decimalValue())
                );
            }
        }

        return new ArrayList<>(consolidadas.values());
    }

    private String gerarBarcode() {
        return "VENDA-" + UUID.randomUUID()
            .toString().replace("-", "")
            .substring(0, 12).toUpperCase();
    }

    private String normalizarSku(String sku) {
        return sku == null ? "" : sku.trim().toUpperCase();
    }

    private String extrairPedido(String observacoes) {
        if (observacoes == null) return "";

        java.util.regex.Matcher matcher =
            java.util.regex.Pattern.compile(
                "N\\s*[º°o]?\\s*Pedido\\s*Loja\\s*:\\s*(\\d+)",
                java.util.regex.Pattern.CASE_INSENSITIVE
            ).matcher(observacoes);

        if (matcher.find()) return matcher.group(1);

        matcher = java.util.regex.Pattern.compile(
            "Pedido\\s*Loja\\s*:\\s*(\\d+)",
            java.util.regex.Pattern.CASE_INSENSITIVE
        ).matcher(observacoes);

        return matcher.find() ? matcher.group(1) : "";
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

        if (value.contains(",") && value.contains(".")) {
            value = value.replace(".", "").replace(",", ".");
        } else {
            value = value.replace(",", ".");
        }

        try {
            return new BigDecimal(value);
        } catch (NumberFormatException exception) {
            return BigDecimal.ZERO;
        }
    }
}
