package br.com.bymed.logistica.dashboard.imports;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import br.com.bymed.logistica.item.ItemRepository;
import br.com.bymed.logistica.lot.*;
import br.com.bymed.logistica.occurrence.Occurrence;
import br.com.bymed.logistica.occurrence.OccurrenceRepository;
import br.com.bymed.logistica.product.ProductRepository;
import org.springframework.stereotype.Service;
import java.math.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Implementa as regras de negócio relacionadas a `DashboardSnapshotAnalytics`.
 */
@Service
public class DashboardSnapshotAnalyticsService {
    private final DashboardImportService imports;
    private final SaleLotRepository salesRepository;
    private final ReshipmentLotRepository reshipmentRepository;
    private final TransferLotRepository transferRepository;
    private final OccurrenceRepository occurrenceRepository;
    private final ItemRepository itemRepository;
    private final ProductRepository productRepository;
    private final ObjectMapper mapper;
    public DashboardSnapshotAnalyticsService(DashboardImportService imports, SaleLotRepository salesRepository,
            ReshipmentLotRepository reshipmentRepository, TransferLotRepository transferRepository,
            OccurrenceRepository occurrenceRepository, ItemRepository itemRepository,
            ProductRepository productRepository, ObjectMapper mapper) {
        this.imports=imports; this.salesRepository=salesRepository; this.reshipmentRepository=reshipmentRepository;
        this.transferRepository=transferRepository; this.occurrenceRepository=occurrenceRepository;
        this.itemRepository=itemRepository; this.productRepository=productRepository; this.mapper=mapper;
    }
    public Map<String,Object> dashboard(LocalDate from, LocalDate to, String uf, String product) {
        if(from!=null&&to!=null&&from.isAfter(to))throw new IllegalArgumentException("A data inicial deve ser anterior à data final.");
        Optional<DashboardImport> found=imports.activeBatch();
        JsonNode p=found.isPresent()?found.get().payload.deepCopy():mapper.createObjectNode();
        LocalDateTime cutoff=found.map(batch->batch.dataCutoffAt!=null?batch.dataCutoffAt:batch.activatedAt).orElse(null);
        appendOperationalRows((ObjectNode)p, cutoff);
        List<JsonNode> sales=rows(p,"LotesVenda"), occs=rows(p,"Ocorrencias"), stock=rows(p,"Itens"), products=rows(p,"Produtos"), reships=rows(p,"LotesReenvio"), transfers=rows(p,"LotesTransferencia");
        sales.sort(Comparator.comparing((JsonNode row)->!val(row,"status").equalsIgnoreCase("bipado")));
        Set<String> orders=new HashSet<>(), sent=new HashSet<>(), open=new HashSet<>(); Map<String,BigDecimal> skuQty=new HashMap<>(); Map<String,String> skuNames=new HashMap<>(); Map<String,Long> ufCounts=new TreeMap<>(), occTypes=new TreeMap<>(), occStates=new TreeMap<>(), monthOrders=new TreeMap<>(), freightModes=new TreeMap<>(); Map<String,BigDecimal> monthRevenue=new TreeMap<>(),ufRevenue=new TreeMap<>(),freightByMode=new TreeMap<>();long openLots=0;
        BigDecimal revenue=BigDecimal.ZERO, freight=BigDecimal.ZERO, units=BigDecimal.ZERO; double leadSum=0; int leadCount=0;
        LocalDate rangeStart=from==null?LocalDate.of(LocalDate.now().getYear(),1,1):from, rangeEnd=to==null?LocalDate.now():to;
        reships=withinPeriod(reships,rangeStart,rangeEnd);transfers=withinPeriod(transfers,rangeStart,rangeEnd);
        boolean occurrencePeriodAvailable=occs.stream().allMatch(o->date(val(o,"created_at"))!=null);
        if(occurrencePeriodAvailable)occs=withinPeriod(occs,rangeStart,rangeEnd);
        for(JsonNode lot:sales){String status=val(lot,"status");boolean shipped=status.equalsIgnoreCase("bipado"), reserved=status.equalsIgnoreCase("reservado");if(!shipped&&!reserved)continue;if(reserved)openLots++;LocalDateTime created=date(val(lot,"created_at")), scanned=date(val(lot,"bipado_at"));
            JsonNode payload=lot.path("pedidos_json");if(payload.isTextual())try{payload=new com.fasterxml.jackson.databind.ObjectMapper().readTree(payload.asText());}catch(Exception ignored){}if(!payload.isObject())continue;
            for(var e:payload.properties()){String order=e.getKey();JsonNode lines=e.getValue();if(!lines.isArray()||orders.contains(order))continue;LocalDateTime event=shipped?(scanned==null?created:scanned):created;if(event!=null&&(event.toLocalDate().isBefore(rangeStart)||event.toLocalDate().isAfter(rangeEnd)))continue;
                BigDecimal orderTotal=BigDecimal.ZERO,orderUnits=BigDecimal.ZERO;String state="";Set<String> orderModes=new HashSet<>();Map<String,BigDecimal> orderFreightByMode=new HashMap<>();for(JsonNode line:lines){String sku=val(line,"sku"),name=val(line,"produto"),lineUf=val(line,"uf");if(uf!=null&&!uf.isBlank()&&!lineUf.equalsIgnoreCase(uf))continue;if(product!=null&&!product.isBlank()&&!sku.equalsIgnoreCase(product)&&!name.equalsIgnoreCase(product))continue;BigDecimal q=number(line,"qtd"),amount=number(line,"valor");if(amount.signum()==0)amount=number(line,"valor_bruto");if(shipped){orderTotal=orderTotal.add(amount);orderUnits=orderUnits.add(q);BigDecimal lineFreight=number(line,"frete");freight=freight.add(lineFreight);String mode=val(line,"modalidade");if(!mode.isBlank()){orderModes.add(mode);orderFreightByMode.merge(mode,lineFreight,BigDecimal::add);}if(!sku.isBlank()){skuQty.merge(sku,q,BigDecimal::add);skuNames.put(sku,name.isBlank()?sku:name);}}if(!lineUf.isBlank())state=lineUf;}
                if(!ufIsBlank(uf)&&state.isBlank())continue;
                orders.add(order);if(shipped)sent.add(order);else open.add(order);if(shipped)orderModes.forEach(mode->{freightModes.merge(mode,1L,Long::sum);freightByMode.merge(mode,orderFreightByMode.getOrDefault(mode,BigDecimal.ZERO),BigDecimal::add);});
                if(shipped&&created!=null&&scanned!=null&&!scanned.isBefore(created)){leadSum+=Duration.between(created,scanned).toMinutes()/60d;leadCount++;}
                if(shipped){units=units.add(orderUnits);if(!state.isBlank()){ufCounts.merge(state,1L,Long::sum);ufRevenue.merge(state,orderTotal,BigDecimal::add);}revenue=revenue.add(orderTotal);if(event!=null){String month=event.toLocalDate().toString().substring(0,7);monthOrders.merge(month,1L,Long::sum);monthRevenue.merge(month,orderTotal,BigDecimal::add);}}
            }
        }
        Map<String,Object> salesData=new LinkedHashMap<>();salesData.put("faturamento",revenue);salesData.put("pedidosEnviados",sent.size());salesData.put("produtosEnviados",units);salesData.put("ticketMedio",sent.isEmpty()?BigDecimal.ZERO:revenue.divide(BigDecimal.valueOf(sent.size()),2,RoundingMode.HALF_UP));salesData.put("mediaPedidosDia",sent.isEmpty()?0:BigDecimal.valueOf(sent.size()).divide(BigDecimal.valueOf(Math.max(1,ChronoUnit.DAYS.between(rangeStart,rangeEnd)+1)),2,RoundingMode.HALF_UP));salesData.put("funil",Map.of("recebidos",orders.size(),"separados",open.size(),"bipados",sent.size(),"expedidos",sent.size(),"entregues","n/d"));List<Map<String,Object>> monthly=new ArrayList<>();monthOrders.forEach((m,n)->monthly.add(Map.of("mes",m,"pedidos",n,"faturamento",monthRevenue.getOrDefault(m,BigDecimal.ZERO))));salesData.put("porMes",monthly);salesData.put("porUf",ufCounts.entrySet().stream().map(e->Map.<String,Object>of("uf",e.getKey(),"pedidos",e.getValue(),"faturamento",ufRevenue.getOrDefault(e.getKey(),BigDecimal.ZERO))).toList());List<Map<String,Object>> top=new ArrayList<>();skuQty.forEach((sku,q)->top.add(Map.of("sku",sku,"produto",skuNames.get(sku),"qtd",q,"mediaMes",q.divide(BigDecimal.valueOf(Math.max(1,ChronoUnit.MONTHS.between(YearMonth.from(rangeStart),YearMonth.from(rangeEnd))+1)),1,RoundingMode.HALF_UP))));top.sort((a,b)->((BigDecimal)b.get("qtd")).compareTo((BigDecimal)a.get("qtd")));salesData.put("top10Produtos",top.stream().limit(10).toList());salesData.put("modalidadesFrete",freightModes);salesData.put("historicoParcial",true);salesData.put("produtosSemVenda",noSales(products,skuQty));salesData.put("produtosFiltro",products.stream().filter(pr->isTrue(val(pr,"ativo"))).map(pr->Map.of("nome",val(pr,"nome"),"sku",val(pr,"sku_ecommerce"))).filter(pr->!((String)pr.get("nome")).isBlank()).toList());
        BigDecimal costReturns=BigDecimal.ZERO,costReship=BigDecimal.ZERO,slaSum=BigDecimal.ZERO;int slaCount=0;long returned=0;List<Map<String,Object>> details=new ArrayList<>();for(JsonNode o:occs){occTypes.merge(or(val(o,"tipo"),"Não informado"),1L,Long::sum);occStates.merge(or(val(o,"status"),"Não informado"),1L,Long::sum);BigDecimal cr=number(o,"custo_devolucao"),cs=number(o,"custo_reenvio");costReturns=costReturns.add(cr);costReship=costReship.add(cs);if(isTrue(val(o,"precisa_devolucao")))returned++;String slaText=val(o,"sla_dias");try{if(!slaText.isBlank()){BigDecimal slaValue=new BigDecimal(slaText);if(slaValue.signum()>=0){slaSum=slaSum.add(slaValue);slaCount++;}}}catch(Exception ignored){}Map<String,Object> detail=new LinkedHashMap<>();detail.put("id",val(o,"id"));detail.put("pedido",val(o,"pedido_numero"));detail.put("produto",val(o,"produto"));detail.put("tipo",val(o,"tipo"));detail.put("slaDias",slaText.isBlank()?"n/d":slaText);detail.put("custo",cr.add(cs));detail.put("devolucao",isTrue(val(o,"precisa_devolucao")));detail.put("reenvio",!val(o,"codigo_reenvio").isBlank());detail.put("status",or(val(o,"status"),"Não informado"));details.add(detail);}
        long reshipSent=countStatus(reships,"bipado"),reshipReserved=countStatus(reships,"reservado"),transferSent=countStatus(transfers,"bipado"),transferReserved=countStatus(transfers,"reservado");Map<String,BigDecimal> transferBySector=new TreeMap<>();for(JsonNode transfer:transfers){String sector=or(val(transfer,"setor_destino"),"Não informado");transferBySector.merge(sector,sumItemLines(transfer.path("itens_json")),BigDecimal::add);} long zero=0,critical=0,okay=0,good=0,activeStock=0;BigDecimal physical=BigDecimal.ZERO,available=BigDecimal.ZERO;for(JsonNode row:stock){if(!isTrue(val(row,"ativo")))continue;activeStock++;BigDecimal q=number(row,"qtd_estoque"),reserved=number(row,"qtd_reservada"),min=number(row,"estoque_minimo"),availableQty=q.subtract(reserved).max(BigDecimal.ZERO);physical=physical.add(q);available=available.add(availableQty);if(q.signum()<=0)zero++;BigDecimal ratio=min.signum()>0?availableQty.multiply(BigDecimal.valueOf(100)).divide(min,2,RoundingMode.HALF_UP):BigDecimal.valueOf(100);BigDecimal limitCritical=number(row,"limite_critico_pct"),limitGood=number(row,"limite_bom_pct");if(availableQty.signum()<=0||ratio.compareTo(limitCritical)<=0)critical++;else if(ratio.compareTo(limitGood)<=0)okay++;else good++;}
        Map<String,Object> occurrenceData=new LinkedHashMap<>();occurrenceData.put("total",occs.size());occurrenceData.put("reenvios",occs.stream().filter(o->!val(o,"codigo_reenvio").isBlank()).count());occurrenceData.put("devolucoes",returned);occurrenceData.put("slaMedioDias",slaCount==0?"n/d":slaSum.divide(BigDecimal.valueOf(slaCount),1,RoundingMode.HALF_UP));occurrenceData.put("custoDevolucoes",costReturns);occurrenceData.put("custoReenvios",costReship);occurrenceData.put("custoTotalFalhas",costReturns.add(costReship));occurrenceData.put("porTipo",occTypes);occurrenceData.put("porStatus",occStates);occurrenceData.put("detalhadas",details);occurrenceData.put("periodoAplicado",occurrencePeriodAvailable);
        Map<String,Object> op=new LinkedHashMap<>();op.put("lotesEmAberto",openLots);op.put("pedidosEmAberto",open.size());op.put("leadTimeHoras",leadCount==0?"n/d":BigDecimal.valueOf(leadSum/leadCount).setScale(1,RoundingMode.HALF_UP));op.put("custoFrete",freight);op.put("reenviosBipados",reshipSent);op.put("reenviosReservados",reshipReserved);op.put("transferenciasBipadas",transferSent);op.put("transferenciasReservadas",transferReserved);op.put("reenviosPorStatus",groups(reships,"status"));op.put("transferenciasPorStatus",groups(transfers,"status"));op.put("reenviosPorMes",byMonth(reships));op.put("transferenciasPorMes",byMonth(transfers));op.put("transferenciaPorSetor",transferBySector);op.put("modalidadeCusto",freightModes.entrySet().stream().map(e->Map.<String,Object>of("modalidade",e.getKey(),"pedidos",e.getValue(),"custoFrete",freightByMode.getOrDefault(e.getKey(),BigDecimal.ZERO))).toList());op.put("estoque",Map.of("zerados",zero,"criticos",critical,"ok",okay,"bons",good,"fisico",physical,"disponivel",available));op.put("ciclosConcluidos",sent.size()+reshipSent+transferSent);
        Map<String,Object> metadata=found.<Map<String,Object>>map(batch->Map.of("id",batch.id,"arquivo",batch.fileName,"importadaEm",batch.activatedAt,"status","ACTIVE","origem","Carga inicial + registros operacionais do site criados após a ativação; LotesVenda contém histórico parcial.")).orElseGet(()->Map.of("status","EMPTY","origem","Sem carga histórica; exibindo dados cadastrados no site."));Map<String,Object> result=new LinkedHashMap<>();result.put("importacao",metadata);result.put("vendas",salesData);result.put("ocorrencias",occurrenceData);result.put("operacional",op);result.put("snapshotEstoque",Map.of("itens",activeStock,"cobertura","n/d","taxaRuptura",activeStock==0?"n/d":BigDecimal.valueOf(zero*100d/activeStock).setScale(1,RoundingMode.HALF_UP)));return result;
    }
    /** Historical rows stay in the immutable imported snapshot. Rows created after activation
     * come from the application's operational tables; inventory and catalog are live state. */
    private void appendOperationalRows(ObjectNode payload, LocalDateTime cutoff) {
        Map<String, Map<String, Integer>> indexes = new HashMap<>();
        indexes.put("LotesVenda", index(payload, "LotesVenda"));
        indexes.put("LotesReenvio", index(payload, "LotesReenvio"));
        indexes.put("LotesTransferencia", index(payload, "LotesTransferencia"));
        indexes.put("Ocorrencias", index(payload, "Ocorrencias"));

        List<SaleLot> sales = cutoff == null ? salesRepository.findAll() : salesRepository.findByCreatedAtAfter(cutoff);
        sales.forEach(x -> append(payload,"LotesVenda", map(
            "id",x.id,"barcode",x.barcode,"pedidos_json",x.pedidosJson,"itens_json",x.itensJson,"status",x.status,
            "created_at",x.createdAt,"bipado_at",x.bipadoAt,"pedidos_meta",x.pedidosMeta), indexes.get("LotesVenda")));
        List<ReshipmentLot> reships = cutoff == null ? reshipmentRepository.findAll() : reshipmentRepository.findByCreatedAtAfter(cutoff);
        reships.forEach(x -> append(payload,"LotesReenvio", map(
            "id",x.id,"barcode",x.barcode,"pedido_numero",x.pedidoNumero,"itens_json",x.itensJson,"status",x.status,
            "created_at",x.createdAt,"bipado_at",x.bipadoAt), indexes.get("LotesReenvio")));
        List<TransferLot> transfers = cutoff == null ? transferRepository.findAll() : transferRepository.findByCreatedAtAfter(cutoff);
        transfers.forEach(x -> append(payload,"LotesTransferencia", map(
            "id",x.id,"barcode",x.barcode,"itens_json",x.itensJson,"setor_destino",x.setorDestino,"status",x.status,
            "created_at",x.createdAt,"bipado_at",x.bipadoAt), indexes.get("LotesTransferencia")));
        List<Occurrence> occurrences = cutoff == null ? occurrenceRepository.findAll() : occurrenceRepository.findByCreatedAtAfter(cutoff);
        occurrences.forEach(x -> append(payload,"Ocorrencias", map(
            "id",x.id,"pedido_numero",x.pedidoNumero,"produto",x.produto,"tipo",x.tipo,"descricao",x.descricao,
            "precisa_devolucao",x.precisaDevolucao,"custo_devolucao",x.custoDevolucao,"codigo_reenvio",x.codigoReenvio,
            "custo_reenvio",x.custoReenvio,"status",x.status,"sla_dias",x.slaDias,"created_at",x.createdAt,"concluida_at",x.concluidaAt), indexes.get("Ocorrencias")));
        var items=mapper.createArrayNode();
        for(ItemRepository.DashboardRow x:itemRepository.findDashboardRowsByAtivoTrue()) items.add(mapper.valueToTree(map("id",x.getId(),"nome",x.getNome(),"codigo_interno",x.getCodigoInterno(),
            "estoque_minimo",x.getEstoqueMinimo(),"qtd_estoque",x.getQuantidadeEstoque(),"qtd_reservada",x.getQuantidadeReservada(),
            "limite_critico_pct",x.getLimiteCriticoPct(),"limite_bom_pct",x.getLimiteBomPct(),"ativo",x.getAtivo())));
        payload.set("Itens",items);
        var products=mapper.createArrayNode();
        for(ProductRepository.DashboardRow x:productRepository.findDashboardRowsByAtivoTrue()) products.add(mapper.valueToTree(map("id",x.getId(),"nome",x.getNome(),"sku_ecommerce",x.getSkuEcommerce(),"ativo",x.getAtivo())));
        payload.set("Produtos",products);
    }
    private Map<String,Object> map(Object... pairs) { Map<String,Object> out=new LinkedHashMap<>(); for(int i=0;i<pairs.length;i+=2) { Object value=pairs[i+1]; out.put((String)pairs[i],value instanceof LocalDateTime date?date.toString():value); } return out; }
    private Map<String,Integer> index(ObjectNode payload,String sheet) {
        Map<String,Integer> positions=new HashMap<>();
        var rows=payload.withArray(sheet);
        for(int i=0;i<rows.size();i++) positions.putIfAbsent(identity(rows.get(i)),i);
        return positions;
    }
    private void append(ObjectNode payload,String sheet,Map<String,Object> row,Map<String,Integer> positions) {
        JsonNode incoming=mapper.valueToTree(row);var rows=payload.withArray(sheet);String key=identity(incoming);
        Integer position=positions.get(key);
        if(position!=null){rows.set(position,incoming);return;}
        positions.put(key,rows.size());
        rows.add(incoming);
    }
    private String identity(JsonNode row) { String id=val(row,"id");if(!id.isBlank())return "id:"+id;String barcode=val(row,"barcode");return barcode.isBlank()?"row:"+row:"barcode:"+barcode; }
    private BigDecimal sumItemLines(JsonNode value) { JsonNode lines=value;if(value.isTextual())try{lines=mapper.readTree(value.asText());}catch(Exception ignored){return BigDecimal.ZERO;}if(!lines.isArray())return BigDecimal.ZERO;BigDecimal total=BigDecimal.ZERO;for(JsonNode line:lines)total=total.add(number(line,"qtd"));return total; }
    private Map<String,Object> noSales(List<JsonNode> products,Map<String,BigDecimal> sales){List<Map<String,Object>> rows=new ArrayList<>();for(JsonNode p:products)if(isTrue(val(p,"ativo"))&&!val(p,"sku_ecommerce").isBlank()&&!sales.containsKey(val(p,"sku_ecommerce")))rows.add(Map.of("produto",val(p,"nome"),"sku",val(p,"sku_ecommerce"),"faixa","Histórico insuficiente","ultimaVenda","Não disponível"));return Map.of("sem30d","n/d","sem60d","n/d","sem90d","n/d","nunca","histórico insuficiente","itens",rows);}
    private List<JsonNode> rows(JsonNode root,String key){List<JsonNode> out=new ArrayList<>();root.path(key).forEach(out::add);return out;}
    private String val(JsonNode n,String k){return n.path(k).isMissingNode()||n.path(k).isNull()?"":n.path(k).asText("").trim();}
    private BigDecimal number(JsonNode n,String k){try{return new BigDecimal(val(n,k).replace(',','.'));}catch(Exception e){return BigDecimal.ZERO;}}
    private boolean isTrue(String s){return s.equalsIgnoreCase("true")||s.equalsIgnoreCase("sim")||s.equals("1");}
    private boolean ufIsBlank(String uf){return uf==null||uf.isBlank();}
    private String or(String s,String fallback){return s.isBlank()?fallback:s;}
    private LocalDateTime date(String s){try{return LocalDateTime.parse(s.replace(' ','T'));}catch(Exception e){try{return OffsetDateTime.parse(s.replace(' ','T')).toLocalDateTime();}catch(Exception ignored){try{return LocalDate.parse(s).atStartOfDay();}catch(Exception ignoredDate){return null;}}}}
    private long countStatus(List<JsonNode> rows,String status){return rows.stream().filter(r->val(r,"status").equalsIgnoreCase(status)).count();}
    private Map<String,Long> groups(List<JsonNode> rows,String key){Map<String,Long> out=new TreeMap<>();rows.forEach(r->out.merge(or(val(r,key),"Não informado"),1L,Long::sum));return out;}
    private List<JsonNode> withinPeriod(List<JsonNode> rows,LocalDate start,LocalDate end){return rows.stream().filter(r->{LocalDateTime dt=date(val(r,"created_at"));return dt!=null&&!dt.toLocalDate().isBefore(start)&&!dt.toLocalDate().isAfter(end);}).toList();}
    private List<Map<String,Object>> byMonth(List<JsonNode> rows){Map<String,Long> count=new TreeMap<>();for(JsonNode r:rows){LocalDateTime dt=date(val(r,"created_at"));if(dt!=null)count.merge(dt.toLocalDate().toString().substring(0,7),1L,Long::sum);}return count.entrySet().stream().map(e->Map.<String,Object>of("mes",e.getKey(),"quantidade",e.getValue())).toList();}
}
