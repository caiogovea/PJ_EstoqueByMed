package br.com.bymed.logistica.dashboard;

import br.com.bymed.logistica.item.Item;
import br.com.bymed.logistica.item.ItemRepository;
import br.com.bymed.logistica.lot.ReshipmentLot;
import br.com.bymed.logistica.lot.ReshipmentLotRepository;
import br.com.bymed.logistica.lot.SaleLot;
import br.com.bymed.logistica.lot.SaleLotRepository;
import br.com.bymed.logistica.lot.TransferLot;
import br.com.bymed.logistica.lot.TransferLotRepository;
import br.com.bymed.logistica.movement.Movement;
import br.com.bymed.logistica.movement.MovementRepository;
import br.com.bymed.logistica.occurrence.Occurrence;
import br.com.bymed.logistica.occurrence.OccurrenceRepository;
import br.com.bymed.logistica.product.Product;
import br.com.bymed.logistica.product.ProductRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Implementa as regras de negócio relacionadas a `DashboardAnalytics`.
 */
@Service
public class DashboardAnalyticsService {

    private final ItemRepository itemRepository;
    private final ProductRepository productRepository;
    private final MovementRepository movementRepository;
    private final SaleLotRepository saleLotRepository;
    private final TransferLotRepository transferLotRepository;
    private final ReshipmentLotRepository reshipmentLotRepository;
    private final OccurrenceRepository occurrenceRepository;

    public DashboardAnalyticsService(
        ItemRepository itemRepository,
        ProductRepository productRepository,
        MovementRepository movementRepository,
        SaleLotRepository saleLotRepository,
        TransferLotRepository transferLotRepository,
        ReshipmentLotRepository reshipmentLotRepository,
        OccurrenceRepository occurrenceRepository
    ) {
        this.itemRepository = itemRepository;
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
        this.saleLotRepository = saleLotRepository;
        this.transferLotRepository = transferLotRepository;
        this.reshipmentLotRepository = reshipmentLotRepository;
        this.occurrenceRepository = occurrenceRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> dashboardEstoque(LocalDate de, LocalDate ate) {
        LocalDate fim = ate != null ? ate : LocalDate.now();
        LocalDate inicio = de != null ? de : LocalDate.of(fim.getYear(), 1, 1);
        long diasPeriodo = Math.max(1, ChronoUnit.DAYS.between(inicio, fim) + 1);
        LocalDateTime inicioDt = inicio.atStartOfDay();
        LocalDateTime fimDt = fim.plusDays(1).atStartOfDay();

        List<Item> itens = itemRepository.findByAtivoTrue();
        List<Product> produtos = productRepository.findByAtivoTrue();
        List<SaleLot> lotesVenda = saleLotRepository.findAll();

        // Registros de movimentação efetivamente ocorridos no período selecionado.
        List<Movement> movimentosPeriodo =
            movementRepository.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                inicioDt, fimDt
            );

        Set<Long> itemIdsComRegistroPeriodo = new HashSet<>();
        Set<String> codigosComRegistroPeriodo = new HashSet<>();

        for (Movement movimento : movimentosPeriodo) {
            if (movimento.itensJson == null || !movimento.itensJson.isArray()) {
                continue;
            }

            for (JsonNode linha : movimento.itensJson) {
                if (linha.hasNonNull("item_id")) {
                    itemIdsComRegistroPeriodo.add(linha.path("item_id").asLong());
                }

                String codigo = linha.path("codigo").asText("")
                    .trim().toUpperCase(Locale.ROOT);

                if (!codigo.isBlank()) {
                    codigosComRegistroPeriodo.add(codigo);
                }
            }
        }

        // Itens cadastrados ou com movimentação dentro do intervalo.
        List<Item> itensPeriodo = itens.stream()
            .filter(item -> {
                boolean criadoNoPeriodo = item.createdAt != null
                    && !item.createdAt.isBefore(inicioDt)
                    && item.createdAt.isBefore(fimDt);

                String codigo = item.codigoInterno != null
                    ? item.codigoInterno.trim().toUpperCase(Locale.ROOT)
                    : "";

                return criadoNoPeriodo
                    || itemIdsComRegistroPeriodo.contains(item.id)
                    || (!codigo.isBlank() && codigosComRegistroPeriodo.contains(codigo));
            })
            .toList();

        Map<String, Item> itemPorCodigo = new HashMap<>();
        Map<Long, BigDecimal> saldoHistoricoPorId = new HashMap<>();
        Map<String, BigDecimal> saldoHistoricoPorCodigo = new HashMap<>();
        Map<String, BigDecimal> saldoPorCategoria = new LinkedHashMap<>();

        // Parte do saldo atual e desfaz as movimentações posteriores ao período.
        for (Item item : itens) {
            if (item.codigoInterno != null) {
                itemPorCodigo.put(
                    item.codigoInterno.trim().toUpperCase(Locale.ROOT),
                    item
                );
            }
            saldoHistoricoPorId.put(item.id, nz(item.quantidadeEstoque));
        }

        LocalDateTime inicioDiaSeguinte = fim.plusDays(1).atStartOfDay();

        List<Movement> movimentosPosteriores =
            movementRepository.findByCreatedAtGreaterThanEqual(inicioDiaSeguinte);

        for (Movement movimento : movimentosPosteriores) {
            if (movimento.itensJson == null || !movimento.itensJson.isArray()) {
                continue;
            }

            String tipo = movimento.tipo != null
                ? movimento.tipo.trim().toLowerCase(Locale.ROOT)
                : "";

            String classe = movimento.classe != null
                ? movimento.classe.trim().toLowerCase(Locale.ROOT)
                : "";

            // Avaria não altera o estoque físico normal.
            if (classe.contains("avaria")) {
                continue;
            }

            boolean entrada = tipo.equals("entrada") || tipo.equals("entrada_nf");
            boolean saida = tipo.equals("saida");
            boolean ajuste = tipo.equals("ajuste_inventario");
            boolean estorno = tipo.equals("estorno");

            if (!entrada && !saida && !ajuste && !estorno) {
                continue;
            }

            for (JsonNode linha : movimento.itensJson) {
                if (!linha.hasNonNull("item_id")) {
                    continue;
                }

                long itemId = linha.path("item_id").asLong();
                BigDecimal quantidade = linha.path("qtd").decimalValue();

                BigDecimal variacao;
                if (entrada) {
                    variacao = quantidade;
                } else if (saida) {
                    variacao = quantidade.negate();
                } else {
                    // Ajustes e estornos guardam a variação com sinal.
                    variacao = quantidade;
                }

                saldoHistoricoPorId.computeIfPresent(
                    itemId,
                    (id, saldoAtual) -> saldoAtual.subtract(variacao)
                );
            }
        }

        // Consolida os saldos por código usando todos os itens para os vínculos.
        // As categorias exibidas, porém, consideram somente itens do período.
        for (Item item : itens) {
            String codigo = item.codigoInterno != null
                ? item.codigoInterno.trim().toUpperCase(Locale.ROOT)
                : "";

            BigDecimal saldoHistorico = saldoHistoricoPorId.getOrDefault(
                item.id,
                nz(item.quantidadeEstoque)
            );

            if (!codigo.isBlank()) {
                saldoHistoricoPorCodigo.put(codigo, saldoHistorico);
            }

        }

        for (Item item : itensPeriodo) {
            BigDecimal saldoHistorico = saldoHistoricoPorId.getOrDefault(
                item.id,
                nz(item.quantidadeEstoque)
            );

            String cat = item.categoria != null
                ? item.categoria.getNome()
                : "SEM CATEGORIA";

            saldoPorCategoria.merge(cat, saldoHistorico, BigDecimal::add);
        }

        Map<String, BigDecimal> qtdVendidaPeriodo = new HashMap<>();
        Map<String, BigDecimal> fatPeriodo = new HashMap<>();
        Set<String> skusComAlgumaVenda = new HashSet<>();

        for (SaleLot lote : lotesVenda) {
            if (!"bipado".equalsIgnoreCase(lote.status) || lote.pedidosJson == null || !lote.pedidosJson.isObject()) continue;
            LocalDateTime ref = lote.bipadoAt != null ? lote.bipadoAt : lote.createdAt;
            boolean noPeriodo = ref != null && !ref.isBefore(inicioDt) && ref.isBefore(fimDt);
            for (var entry : lote.pedidosJson.properties()) {
                JsonNode linhas = entry.getValue();
                if (!linhas.isArray()) continue;
                for (JsonNode linha : linhas) {
                    String sku = linha.path("sku").asText("").trim().toUpperCase(Locale.ROOT);
                    if (sku.isBlank()) continue;
                    if (noPeriodo) {
                        skusComAlgumaVenda.add(sku);
                        BigDecimal q = linha.path("qtd").decimalValue();
                        BigDecimal v = linha.path("valor").decimalValue();
                        qtdVendidaPeriodo.merge(sku, q, BigDecimal::add);
                        fatPeriodo.merge(sku, v, BigDecimal::add);
                    }
                }
            }
        }

        List<Product> produtosPeriodo = new ArrayList<>();

        for (Product produto : produtos) {
            String sku = produto.skuEcommerce != null
                ? produto.skuEcommerce.trim().toUpperCase(Locale.ROOT)
                : "";

            boolean criadoNoPeriodo = produto.createdAt != null
                && !produto.createdAt.isBefore(inicioDt)
                && produto.createdAt.isBefore(fimDt);

            String codigoEstoque = produto.codigoEstoque != null
                ? produto.codigoEstoque.trim().toUpperCase(Locale.ROOT)
                : "";

            boolean temMovimentacaoVinculada =
                !codigoEstoque.isBlank()
                && codigosComRegistroPeriodo.contains(codigoEstoque);

            if (Boolean.TRUE.equals(produto.composto)
                && produto.componentesJson != null
                && produto.componentesJson.isArray()) {
                for (JsonNode componente : produto.componentesJson) {
                    String codigoComponente = componente.path("codigo")
                        .asText(componente.path("codigo_interno").asText(""))
                        .trim().toUpperCase(Locale.ROOT);

                    if (!codigoComponente.isBlank()
                        && codigosComRegistroPeriodo.contains(codigoComponente)) {
                        temMovimentacaoVinculada = true;
                        break;
                    }
                }
            }

            boolean vendidoNoPeriodo = qtdVendidaPeriodo.containsKey(sku);

            if (criadoNoPeriodo || vendidoNoPeriodo || temMovimentacaoVinculada) {
                produtosPeriodo.add(produto);
            }
        }

        produtos = produtosPeriodo;

        Set<String> codigosItensRepresentados = new HashSet<>();
        for (Product produto : produtos) {
            if (!Boolean.TRUE.equals(produto.composto)
                && produto.codigoEstoque != null
                && !produto.codigoEstoque.isBlank()) {
                codigosItensRepresentados.add(
                    produto.codigoEstoque.trim().toUpperCase(Locale.ROOT)
                );
            }
        }

        List< Map<String, Object> > tabelaProdutos = new ArrayList<>();
        Map<String, Long> contagemStatus = new LinkedHashMap<>();
        List<BigDecimal> coberturasCalculaveis = new ArrayList<>();
        long riscoRuptura = 0, semHistoricoOuMov = 0, prev7 = 0, prev15 = 0, prev30 = 0;
        long comMov = 0, semMov = 0, baixoGiro = 0, semVinculo = 0;

        for (Product p : produtos) {
            String sku = p.skuEcommerce != null ? p.skuEcommerce.trim().toUpperCase(Locale.ROOT) : "";
            BigDecimal saldo = calcularSaldoProduto(p, saldoHistoricoPorCodigo);
            BigDecimal ideal = calcularIdealProduto(p, itemPorCodigo);
            boolean vinculado = saldo != null;
            BigDecimal saldoEfetivo = saldo != null ? saldo : BigDecimal.ZERO;
            BigDecimal saidas = qtdVendidaPeriodo.getOrDefault(sku, BigDecimal.ZERO);

            String status;
            BigDecimal coberturaDias = null;

            if (!vinculado) {
                status = "Sem vínculo";
                semVinculo++;
                semHistoricoOuMov++;
            } else if (saidas.compareTo(BigDecimal.ZERO) > 0) {
                comMov++;
                BigDecimal ritmoDiario = saidas.divide(BigDecimal.valueOf(diasPeriodo), 6, RoundingMode.HALF_UP);
                coberturaDias = saldoEfetivo.divide(ritmoDiario, 1, RoundingMode.HALF_UP);
                coberturasCalculaveis.add(coberturaDias);
                if (saldoEfetivo.compareTo(BigDecimal.ZERO) <= 0 || saldoEfetivo.compareTo(ideal) < 0 || coberturaDias.compareTo(BigDecimal.valueOf(15)) <= 0) {
                    status = "Risco de ruptura";
                    riscoRuptura++;
                } else if (coberturaDias.compareTo(BigDecimal.valueOf(180)) > 0) {
                    status = "Baixo giro";
                    baixoGiro++;
                } else {
                    status = "Cobertura adequada";
                }
                if (coberturaDias.compareTo(BigDecimal.valueOf(7)) <= 0) prev7++;
                if (coberturaDias.compareTo(BigDecimal.valueOf(15)) <= 0) prev15++;
                if (coberturaDias.compareTo(BigDecimal.valueOf(30)) <= 0) prev30++;
            } else {
                semMov++;
                semHistoricoOuMov++;
                status = skusComAlgumaVenda.contains(sku) ? "Sem movimentação" : "Sem histórico de venda";
                if (saldoEfetivo.compareTo(BigDecimal.ZERO) <= 0 && ideal.compareTo(BigDecimal.ZERO) > 0) {
                    status = "Risco de ruptura";
                    riscoRuptura++;
                }
            }

            contagemStatus.merge(status, 1L, Long::sum);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", p.id);
            row.put("sku", sku);
            row.put("nome", p.nome);
            row.put("composto", Boolean.TRUE.equals(p.composto));
            row.put("componentesCount", p.componentesJson != null && p.componentesJson.isArray() ? p.componentesJson.size() : 0);
            row.put("coberturaDias", coberturaDias);
            row.put("ideal", ideal);
            row.put("status", status);
            row.put("saldo", saldoEfetivo);
            row.put("previsaoRuptura", coberturaDias);
            tabelaProdutos.add(row);
        }

        // Inclui os itens ativos do estoque que ainda não aparecem
        // vinculados a um produto simples na matriz byMED.
        for (Item item : itensPeriodo) {
            String codigo = item.codigoInterno != null
                ? item.codigoInterno.trim().toUpperCase(Locale.ROOT)
                : "";

            if (!codigo.isBlank() && codigosItensRepresentados.contains(codigo)) {
                continue;
            }

            BigDecimal saldoItem = saldoHistoricoPorId.getOrDefault(
                item.id,
                nz(item.quantidadeEstoque)
            );
            BigDecimal idealItem = nz(item.estoqueMinimo);

            String statusItem = idealItem.compareTo(BigDecimal.ZERO) > 0
                && saldoItem.compareTo(idealItem) < 0
                ? "Risco de ruptura"
                : "Sem histórico de venda";

            if ("Risco de ruptura".equals(statusItem)) {
                riscoRuptura++;
            } else {
                semHistoricoOuMov++;
                semMov++;
            }

            contagemStatus.merge(statusItem, 1L, Long::sum);

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", "item-" + item.id);
            row.put("sku", codigo);
            row.put("nome", item.nome);
            row.put("composto", false);
            row.put("componentesCount", 0);
            row.put("coberturaDias", null);
            row.put("ideal", idealItem);
            row.put("status", statusItem);
            row.put("saldo", saldoItem);
            row.put("previsaoRuptura", null);
            tabelaProdutos.add(row);
        }

        coberturasCalculaveis.sort(Comparator.naturalOrder());
        BigDecimal coberturaMediana = BigDecimal.ZERO;
        if (!coberturasCalculaveis.isEmpty()) {
            int mid = coberturasCalculaveis.size() / 2;
            coberturaMediana = coberturasCalculaveis.get(mid);
        }

        List< Map<String, Object> > curvaAbc = montarCurvaAbc(produtos, qtdVendidaPeriodo, fatPeriodo);

        List< Map<String, Object> > comCobertura = tabelaProdutos.stream()
            .filter(r -> r.get("coberturaDias") != null)
            .toList();
        List< Map<String, Object> > menorCobertura = comCobertura.stream()
            .sorted(Comparator.comparing(r -> (BigDecimal) r.get("coberturaDias")))
            .limit(8).toList();
        List< Map<String, Object> > maiorCobertura = comCobertura.stream()
            .sorted(Comparator.comparing((Map<String, Object> r) -> (BigDecimal) r.get("coberturaDias")).reversed())
            .limit(8).toList();

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("periodo", Map.of("de", inicio, "ate", fim, "dias", diasPeriodo));
        resp.put("totalProdutos", tabelaProdutos.size());
        resp.put("riscoRuptura", riscoRuptura);
        resp.put("coberturaMediana", coberturaMediana);
        resp.put("semHistoricoOuMov", semHistoricoOuMov);
        resp.put("previsao7d", prev7);
        resp.put("previsao15d", prev15);
        resp.put("previsao30d", prev30);
        resp.put("estoquePorStatus", contagemStatus);
        resp.put("porCategoria", saldoPorCategoria);
        resp.put("maiorCobertura", maiorCobertura);
        resp.put("menorCobertura", menorCobertura);
        resp.put("resumoGiro", Map.of("comMovimentacao", comMov, "semMovimentacao", semMov, "baixoGiro", baixoGiro, "semVinculo", semVinculo));
        resp.put("curvaAbc", curvaAbc);
        resp.put("produtos", tabelaProdutos);
        return resp;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> dashboardGeral(LocalDate de, LocalDate ate, String ufFiltro, String produtoFiltro) {
        LocalDate fim = ate != null ? ate : LocalDate.now();
        LocalDate inicio = de != null ? de : LocalDate.of(fim.getYear(), 1, 1);
        long diasPeriodo = Math.max(1, ChronoUnit.DAYS.between(inicio, fim) + 1);
        LocalDateTime inicioDt = inicio.atStartOfDay();
        LocalDateTime fimDt = fim.plusDays(1).atStartOfDay();

        List<SaleLot> lotesVenda = saleLotRepository.findAll();
        List<TransferLot> lotesTransf = transferLotRepository.findAll();
        List<ReshipmentLot> lotesReenvio = reshipmentLotRepository.findAll();
        List<Occurrence> ocorrencias = occurrenceRepository.findAll();
        List<Product> produtosAtivos = productRepository.findByAtivoTrue();

        BigDecimal faturamento = BigDecimal.ZERO;
        BigDecimal custoFrete = BigDecimal.ZERO;
        long pedidosEnviados = 0, pedidosRecebidos = 0, pedidosSeparados = 0;
        BigDecimal produtosEnviados = BigDecimal.ZERO;

        Map<String, Map<String, Object>> porMes = new TreeMap<>();
        Map<String, Map<String, Object>> porUf = new LinkedHashMap<>();
        Map<String, BigDecimal> qtdPorProduto = new HashMap<>();
        Map<String, LocalDateTime> ultimaVendaPorSku = new HashMap<>();
        Map<String, Map<String, Object>> modalidadeCusto = new LinkedHashMap<>();
        List<Double> leadTimesHoras = new ArrayList<>();
        long lotesAberto = 0, pedidosAberto = 0, vendasBipadas = 0;

        for (SaleLot lote : lotesVenda) {
            if ("cancelado".equalsIgnoreCase(lote.status)) continue;
            int qtdPedidosLote = lote.pedidosJson != null && lote.pedidosJson.isObject() ? lote.pedidosJson.size() : 0;
            boolean criadoNoPeriodo = lote.createdAt != null && !lote.createdAt.isBefore(inicioDt) && lote.createdAt.isBefore(fimDt);
            if (criadoNoPeriodo) pedidosRecebidos += qtdPedidosLote;

            if ("reservado".equalsIgnoreCase(lote.status)) {
                lotesAberto++;
                pedidosAberto += qtdPedidosLote;
                if (criadoNoPeriodo) pedidosSeparados += qtdPedidosLote;
            }

            if (!"bipado".equalsIgnoreCase(lote.status) || lote.pedidosJson == null || !lote.pedidosJson.isObject()) continue;
            LocalDateTime bipado = lote.bipadoAt != null ? lote.bipadoAt : lote.createdAt;
            if (bipado == null) continue;

            // Atualiza última venda global para o painel "Produtos sem venda"
            lote.pedidosJson.properties().forEach(e -> {
                if (e.getValue().isArray()) {
                    for (JsonNode ln : e.getValue()) {
                        String sku = ln.path("sku").asText("").trim().toUpperCase(Locale.ROOT);
                        if (!sku.isBlank()) {
                            ultimaVendaPorSku.merge(sku, bipado, (a, b) -> a.isAfter(b) ? a : b);
                        }
                    }
                }
            });

            if (bipado.isBefore(inicioDt) || !bipado.isBefore(fimDt)) continue;
            vendasBipadas++;
            if (lote.createdAt != null && lote.bipadoAt != null) {
                leadTimesHoras.add(Duration.between(lote.createdAt, lote.bipadoAt).toMinutes() / 60.0);
            }

            String mesKey = YearMonth.from(bipado).toString();
            for (var entry : lote.pedidosJson.properties()) {
                String pedidoId = entry.getKey();
                JsonNode meta = lote.pedidosMeta != null ? lote.pedidosMeta.path(pedidoId) : null;
                String uf = meta != null ? meta.path("uf").asText("").trim().toUpperCase(Locale.ROOT) : "";
                if (ufFiltro != null && !ufFiltro.isBlank() && !ufFiltro.equalsIgnoreCase(uf)) continue;

                BigDecimal valPed = BigDecimal.ZERO;
                BigDecimal qtdPed = BigDecimal.ZERO;
                boolean casouProd = (produtoFiltro == null || produtoFiltro.isBlank());
                if (entry.getValue().isArray()) {
                    for (JsonNode ln : entry.getValue()) {
                        String nomeProd = ln.path("produto").asText(ln.path("sku").asText(""));
                        if (produtoFiltro != null && !produtoFiltro.isBlank() && !nomeProd.toLowerCase(Locale.ROOT).contains(produtoFiltro.toLowerCase(Locale.ROOT))) {
                            continue;
                        }
                        casouProd = true;
                        BigDecimal q = ln.path("qtd").decimalValue();
                        BigDecimal v = ln.path("valor").decimalValue();
                        qtdPed = qtdPed.add(q);
                        valPed = valPed.add(v);
                        qtdPorProduto.merge(nomeProd, q, BigDecimal::add);
                    }
                }
                if (!casouProd) continue;

                pedidosEnviados++;
                produtosEnviados = produtosEnviados.add(qtdPed);
                faturamento = faturamento.add(valPed);

                BigDecimal fretePed = meta != null ? meta.path("frete").decimalValue() : BigDecimal.ZERO;
                custoFrete = custoFrete.add(fretePed);
                String mod = meta != null ? meta.path("modalidade").asText(fretePed.compareTo(BigDecimal.ZERO) <= 0 ? "Frete grátis" : "Outros") : "Outros";

                Map<String, Object> m = porMes.computeIfAbsent(mesKey, k -> new LinkedHashMap<>(Map.of("mes", k, "pedidos", 0L, "faturamento", BigDecimal.ZERO)));
                m.put("pedidos", ((Long) m.get("pedidos")) + 1L);
                m.put("faturamento", ((BigDecimal) m.get("faturamento")).add(valPed));

                String ufKey = uf.isBlank() ? "N/D" : uf;
                Map<String, Object> u = porUf.computeIfAbsent(ufKey, k -> new LinkedHashMap<>(Map.of("uf", k, "pedidos", 0L, "faturamento", BigDecimal.ZERO)));
                u.put("pedidos", ((Long) u.get("pedidos")) + 1L);
                u.put("faturamento", ((BigDecimal) u.get("faturamento")).add(valPed));

                Map<String, Object> modMap = modalidadeCusto.computeIfAbsent(mod, k -> new LinkedHashMap<>(Map.of("modalidade", k, "pedidos", 0L, "custoFrete", BigDecimal.ZERO)));
                modMap.put("pedidos", ((Long) modMap.get("pedidos")) + 1L);
                modMap.put("custoFrete", ((BigDecimal) modMap.get("custoFrete")).add(fretePed));
            }
        }

        // Ocorrências no período
        long totalOcorr = 0, oReenv = 0, oDev = 0;
        BigDecimal custoDev = BigDecimal.ZERO, custoReenv = BigDecimal.ZERO;
        Map<String, Long> ocorrPorTipo = new LinkedHashMap<>();
        List<Double> slas = new ArrayList<>();
        List< Map<String, Object> > ocorrDetalhadas = new ArrayList<>();

        for (Occurrence o : ocorrencias) {
            if (o.createdAt == null || o.createdAt.isBefore(inicioDt) || !o.createdAt.isBefore(fimDt)) continue;
            totalOcorr++;
            if (Boolean.TRUE.equals(o.precisaDevolucao)) oDev++;
            if (o.codigoReenvio != null && !o.codigoReenvio.isBlank()) oReenv++;
            custoDev = custoDev.add(nz(o.custoDevolucao));
            custoReenv = custoReenv.add(nz(o.custoReenvio));
            ocorrPorTipo.merge(o.tipo != null ? o.tipo : "Outros", 1L, Long::sum);
            Double slaDias = null;
            if (o.concluidaAt != null) {
                slaDias = Duration.between(o.createdAt, o.concluidaAt).toMinutes() / 1440.0;
                slas.add(slaDias);
            }
            Map<String, Object> det = new LinkedHashMap<>();
            det.put("id", o.id);
            det.put("pedido", o.pedidoNumero);
            det.put("tipo", o.tipo);
            det.put("produto", o.produto);
            det.put("devolucao", Boolean.TRUE.equals(o.precisaDevolucao));
            det.put("reenvio", o.codigoReenvio != null && !o.codigoReenvio.isBlank());
            det.put("slaDias", slaDias);
            det.put("custo", nz(o.custoDevolucao).add(nz(o.custoReenvio)));
            ocorrDetalhadas.add(det);
        }

        // Transferências e Reenvios
        long tiBipadas = 0, reenvBipados = 0;
        Map<String, BigDecimal> transfPorSetor = new LinkedHashMap<>();
        BigDecimal totalSaidaTransf = BigDecimal.ZERO, totalSaidaReenv = BigDecimal.ZERO;

        for (TransferLot t : lotesTransf) {
            if ("reservado".equalsIgnoreCase(t.status)) lotesAberto++;
            if (!"bipado".equalsIgnoreCase(t.status)) continue;
            LocalDateTime ref = t.bipadoAt != null ? t.bipadoAt : t.createdAt;
            if (ref == null || ref.isBefore(inicioDt) || !ref.isBefore(fimDt)) continue;
            tiBipadas++;
            BigDecimal sum = somarQtdLinhas(t.itensJson);
            totalSaidaTransf = totalSaidaTransf.add(sum);
            transfPorSetor.merge(t.setorDestino != null ? t.setorDestino : "Outros", sum, BigDecimal::add);
        }
        for (ReshipmentLot r : lotesReenvio) {
            if ("reservado".equalsIgnoreCase(r.status)) lotesAberto++;
            if (!"bipado".equalsIgnoreCase(r.status)) continue;
            LocalDateTime ref = r.bipadoAt != null ? r.bipadoAt : r.createdAt;
            if (ref == null || ref.isBefore(inicioDt) || !ref.isBefore(fimDt)) continue;
            reenvBipados++;
            totalSaidaReenv = totalSaidaReenv.add(somarQtdLinhas(r.itensJson));
        }

        // Produtos sem venda (30/60/90d/nunca)
        long sem30 = 0, sem60 = 0, sem90 = 0, nunca = 0;
        List< Map<String, Object> > listaSemVenda = new ArrayList<>();
        for (Product p : produtosAtivos) {
            String sku = p.skuEcommerce != null ? p.skuEcommerce.trim().toUpperCase(Locale.ROOT) : "";
            LocalDateTime ult = ultimaVendaPorSku.get(sku);
            String faixa;
            if (ult == null) {
                nunca++;
                faixa = "Nunca";
            } else {
                long dias = ChronoUnit.DAYS.between(ult.toLocalDate(), fim);
                if (dias >= 90) { sem90++; faixa = dias + " d"; }
                else if (dias >= 60) { sem60++; faixa = dias + " d"; }
                else if (dias >= 30) { sem30++; faixa = dias + " d"; }
                else continue;
            }
            listaSemVenda.add(Map.of("produto", p.nome, "sku", sku, "faixa", faixa, "ultimaVenda", ult != null ? ult.toLocalDate().toString() : "n/d"));
        }

        double meses = Math.max(1.0, diasPeriodo / 30.0);
        List< Map<String, Object> > top10 = qtdPorProduto.entrySet().stream()
            .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
            .limit(10)
            .map(e -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("produto", e.getKey());
                m.put("qtd", e.getValue());
                m.put("mediaMes", e.getValue().divide(BigDecimal.valueOf(meses), 1, RoundingMode.HALF_UP));
                return m;
            }).toList();

        BigDecimal ticketMedio = pedidosEnviados > 0
            ? faturamento.divide(BigDecimal.valueOf(pedidosEnviados), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        BigDecimal mediaPedDia = BigDecimal.valueOf(pedidosEnviados).divide(BigDecimal.valueOf(diasPeriodo), 1, RoundingMode.HALF_UP);

        Map<String, Object> vendasSec = new LinkedHashMap<>();
        vendasSec.put("faturamento", faturamento);
        vendasSec.put("pedidosEnviados", pedidosEnviados);
        vendasSec.put("produtosEnviados", produtosEnviados);
        vendasSec.put("ticketMedio", ticketMedio);
        vendasSec.put("mediaPedidosDia", mediaPedDia);
        vendasSec.put("funil", Map.of("recebidos", pedidosRecebidos, "separados", pedidosSeparados, "bipados", pedidosEnviados, "expedidos", pedidosEnviados, "entregues", "n/d"));
        vendasSec.put("porMes", new ArrayList<>(porMes.values()));
        vendasSec.put("porUf", porUf.values().stream().sorted(Comparator.comparing((Map<String, Object> u) -> (Long) u.get("pedidos")).reversed()).toList());
        vendasSec.put("top10Produtos", top10);
        vendasSec.put("produtosSemVenda", Map.of("sem30d", sem30, "sem60d", sem60, "sem90d", sem90, "nunca", nunca, "itens", listaSemVenda));

        double slaMedio = slas.isEmpty() ? 0.0 : slas.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        Map<String, Object> ocorrSec = new LinkedHashMap<>();
        ocorrSec.put("total", totalOcorr);
        ocorrSec.put("reenvios", oReenv);
        ocorrSec.put("devolucoes", oDev);
        ocorrSec.put("slaMedioDias", Math.round(slaMedio * 10.0) / 10.0);
        ocorrSec.put("custoDevolucoes", custoDev);
        ocorrSec.put("custoReenvios", custoReenv);
        ocorrSec.put("custoTotalFalhas", custoDev.add(custoReenv));
        ocorrSec.put("porTipo", ocorrPorTipo);
        ocorrSec.put("detalhadas", ocorrDetalhadas);

        leadTimesHoras.sort(Comparator.naturalOrder());
        double leadMediana = leadTimesHoras.isEmpty() ? 0.0 : leadTimesHoras.get(leadTimesHoras.size() / 2);
        Map<String, Object> operSec = new LinkedHashMap<>();
        operSec.put("lotesEmAberto", lotesAberto);
        operSec.put("pedidosEmAberto", pedidosAberto);
        operSec.put("leadTimeHoras", Math.round(leadMediana * 10.0) / 10.0);
        operSec.put("custoFrete", custoFrete);
        operSec.put("saidasPorTipo", Map.of("Venda", produtosEnviados, "Transferencia", totalSaidaTransf, "Reenvio", totalSaidaReenv));
        operSec.put("modalidadeCusto", new ArrayList<>(modalidadeCusto.values()));
        operSec.put("transferenciaPorSetor", transfPorSetor);
        operSec.put("vendasBipadas", vendasBipadas);
        operSec.put("tiBipadas", tiBipadas);
        operSec.put("reenviosBipados", reenvBipados);
        operSec.put("ciclosConcluidos", vendasBipadas + tiBipadas + reenvBipados);

        return Map.of("periodo", Map.of("de", inicio, "ate", fim), "vendas", vendasSec, "ocorrencias", ocorrSec, "operacional", operSec);
    }

    private BigDecimal calcularSaldoProduto(
        Product p,
        Map<String, BigDecimal> saldoPorCodigo
    ) {
        if (Boolean.TRUE.equals(p.composto)) {
            if (p.componentesJson == null
                || !p.componentesJson.isArray()
                || p.componentesJson.isEmpty()) {
                return null;
            }

            BigDecimal minKits = null;

            for (JsonNode c : p.componentesJson) {
                String cod = c.path("codigo")
                    .asText(c.path("codigo_interno").asText(""))
                    .trim()
                    .toUpperCase(Locale.ROOT);

                BigDecimal saldoComponente = saldoPorCodigo.get(cod);
                if (saldoComponente == null) {
                    return null;
                }

                BigDecimal qComp = c.hasNonNull("qtd")
                    && c.path("qtd").decimalValue().compareTo(BigDecimal.ZERO) > 0
                    ? c.path("qtd").decimalValue()
                    : BigDecimal.ONE;

                BigDecimal kits = saldoComponente.divide(
                    qComp,
                    0,
                    RoundingMode.FLOOR
                );

                minKits = minKits == null || kits.compareTo(minKits) < 0
                    ? kits
                    : minKits;
            }

            return minKits;
        }

        String cod = p.codigoEstoque != null
            ? p.codigoEstoque.trim().toUpperCase(Locale.ROOT)
            : "";

        return saldoPorCodigo.get(cod);
    }

    private BigDecimal calcularIdealProduto(Product p, Map<String, Item> itemPorCodigo) {
        if (Boolean.TRUE.equals(p.composto)) {
            if (p.componentesJson == null || !p.componentesJson.isArray()) return BigDecimal.ZERO;
            BigDecimal maxMin = BigDecimal.ZERO;
            for (JsonNode c : p.componentesJson) {
                String cod = c.path("codigo").asText(c.path("codigo_interno").asText("")).trim().toUpperCase(Locale.ROOT);
                Item it = itemPorCodigo.get(cod);
                if (it != null && nz(it.estoqueMinimo).compareTo(maxMin) > 0) maxMin = nz(it.estoqueMinimo);
            }
            return maxMin;
        }
        String cod = p.codigoEstoque != null ? p.codigoEstoque.trim().toUpperCase(Locale.ROOT) : "";
        Item it = itemPorCodigo.get(cod);
        return it != null ? nz(it.estoqueMinimo) : BigDecimal.ZERO;
    }

    private List< Map<String, Object> > montarCurvaAbc(List<Product> produtos, Map<String, BigDecimal> qtdMap, Map<String, BigDecimal> fatMap) {
        BigDecimal totalFat = fatMap.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        List< Map<String, Object> > itens = new ArrayList<>();
        for (Product p : produtos) {
            String sku = p.skuEcommerce != null ? p.skuEcommerce.trim().toUpperCase(Locale.ROOT) : "";
            BigDecimal fat = fatMap.getOrDefault(sku, BigDecimal.ZERO);
            BigDecimal qtd = qtdMap.getOrDefault(sku, BigDecimal.ZERO);
            if (fat.compareTo(BigDecimal.ZERO) <= 0 && qtd.compareTo(BigDecimal.ZERO) <= 0) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("produto", p.nome);
            m.put("sku", sku);
            m.put("qtd", qtd);
            m.put("faturamento", fat);
            itens.add(m);
        }
        itens.sort(Comparator.comparing((Map<String, Object> m) -> (BigDecimal) m.get("faturamento")).reversed());
        BigDecimal acum = BigDecimal.ZERO;
        for (Map<String, Object> m : itens) {
            BigDecimal fat = (BigDecimal) m.get("faturamento");
            acum = acum.add(fat);
            BigDecimal pct = totalFat.compareTo(BigDecimal.ZERO) > 0
                ? acum.multiply(BigDecimal.valueOf(100)).divide(totalFat, 1, RoundingMode.HALF_UP) : BigDecimal.ZERO;
            m.put("pctAcumulado", pct);
            m.put("classe", pct.compareTo(BigDecimal.valueOf(80)) <= 0 ? "A" : pct.compareTo(BigDecimal.valueOf(95)) <= 0 ? "B" : "C");
        }
        return itens;
    }

    private BigDecimal somarQtdLinhas(JsonNode itensJson) {
        BigDecimal total = BigDecimal.ZERO;
        if (itensJson != null && itensJson.isArray()) {
            for (JsonNode n : itensJson) total = total.add(n.path("qtd").decimalValue());
        }
        return total;
    }

    private BigDecimal nz(BigDecimal v) { return v == null ? BigDecimal.ZERO : v; }
}
