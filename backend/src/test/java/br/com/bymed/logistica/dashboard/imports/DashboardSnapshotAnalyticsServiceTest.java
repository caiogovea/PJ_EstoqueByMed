package br.com.bymed.logistica.dashboard.imports;

import com.fasterxml.jackson.databind.ObjectMapper;
import br.com.bymed.logistica.item.ItemRepository;
import br.com.bymed.logistica.item.Item;
import br.com.bymed.logistica.lot.*;
import br.com.bymed.logistica.occurrence.OccurrenceRepository;
import br.com.bymed.logistica.product.ProductRepository;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Verifica o comportamento de `DashboardSnapshotAnalyticsServiceTest` e protege os fluxos cobertos por esta suíte.
 */
class DashboardSnapshotAnalyticsServiceTest {
    private final ObjectMapper mapper=new ObjectMapper();
    private DashboardSnapshotAnalyticsService service(DashboardImportService imports) {
        return new DashboardSnapshotAnalyticsService(imports,mock(SaleLotRepository.class),mock(ReshipmentLotRepository.class),
            mock(TransferLotRepository.class),mock(OccurrenceRepository.class),mock(ItemRepository.class),mock(ProductRepository.class),mapper);
    }

    @Test void computesOrderRevenueStockAndSkipsInvalidSlaWithoutUsingReservationsAsPhysicalStock() throws Exception {
        DashboardImportService imports=mock(DashboardImportService.class);DashboardImport batch=new DashboardImport();batch.id=UUID.randomUUID();batch.fileName="snapshot.xlsx";batch.status="ACTIVE";batch.activatedAt=java.time.LocalDateTime.now();
        batch.payload=mapper.readTree("""
          {"LotesVenda":[{"status":"bipado","created_at":"2025-01-02T09:00:00","bipado_at":"2025-01-02T10:00:00","pedidos_json":{"P-1":[{"sku":"SKU1","produto":"Produto 1","qtd":2,"valor":120,"uf":"SP","frete":10,"modalidade":"PAC"}]},"itens_json":[]},{"status":"bipado","created_at":"2025-01-02T09:00:00","bipado_at":"2025-01-02T10:00:00","pedidos_json":{"P-2":[{"sku":"SKU1","produto":"Produto 1","qtd":1,"valor":30,"uf":"RJ"}]},"itens_json":[]}],
          "LotesReenvio":[],"LotesTransferencia":[],"Ocorrencias":[{"pedido_numero":"P-1","produto":"Produto 1","tipo":"Avaria","status":"FECHADA","sla_dias":"inválido","precisa_devolucao":"true","custo_devolucao":"20"}],
          "Itens":[{"id":"1","nome":"Item 1","qtd_estoque":"10","qtd_reservada":"8","estoque_minimo":"2","ativo":"true"}],"Produtos":[{"id":"1","nome":"Produto 1","sku_ecommerce":"SKU1","ativo":"true"},{"id":"2","nome":"Produto sem evidência","sku_ecommerce":"SKU2","ativo":"true"}]}
          """);when(imports.activeBatch()).thenReturn(Optional.of(batch));
        var itemRepository=mock(ItemRepository.class);var liveItem=mock(ItemRepository.DashboardRow.class);when(liveItem.getId()).thenReturn(1L);when(liveItem.getNome()).thenReturn("Item 1");when(liveItem.getAtivo()).thenReturn(true);when(liveItem.getQuantidadeEstoque()).thenReturn(new java.math.BigDecimal("10"));when(liveItem.getQuantidadeReservada()).thenReturn(new java.math.BigDecimal("8"));when(liveItem.getEstoqueMinimo()).thenReturn(new java.math.BigDecimal("2"));when(liveItem.getLimiteCriticoPct()).thenReturn(java.math.BigDecimal.ZERO);when(liveItem.getLimiteBomPct()).thenReturn(new java.math.BigDecimal("70"));when(itemRepository.findDashboardRowsByAtivoTrue()).thenReturn(List.of(liveItem));
        var products=mock(ProductRepository.class);var product1=mock(ProductRepository.DashboardRow.class);when(product1.getNome()).thenReturn("Produto 1");when(product1.getSkuEcommerce()).thenReturn("SKU1");when(product1.getAtivo()).thenReturn(true);var product2=mock(ProductRepository.DashboardRow.class);when(product2.getNome()).thenReturn("Produto sem evidência");when(product2.getSkuEcommerce()).thenReturn("SKU2");when(product2.getAtivo()).thenReturn(true);when(products.findDashboardRowsByAtivoTrue()).thenReturn(List.of(product1,product2));
        var result=new DashboardSnapshotAnalyticsService(imports,mock(SaleLotRepository.class),mock(ReshipmentLotRepository.class),mock(TransferLotRepository.class),mock(OccurrenceRepository.class),itemRepository,products,mapper).dashboard(LocalDate.of(2025,1,1),LocalDate.of(2025,12,31),null,null);
        Map<?,?> sales=(Map<?,?>)result.get("vendas");assertEquals(2,sales.get("pedidosEnviados"));assertEquals(150,((java.math.BigDecimal)sales.get("faturamento")).intValue());assertEquals(true,sales.get("historicoParcial"));
        Map<?,?> stock=(Map<?,?>)((Map<?,?>)result.get("operacional")).get("estoque");assertEquals(10,((java.math.BigDecimal)stock.get("fisico")).intValue());
        Map<?,?> occurrences=(Map<?,?>)result.get("ocorrencias");assertEquals("n/d",occurrences.get("slaMedioDias"));assertEquals(1L,occurrences.get("devolucoes"));
        Map<?,?> noSales=(Map<?,?>)sales.get("produtosSemVenda");assertEquals("histórico insuficiente",noSales.get("nunca"));assertEquals("Histórico insuficiente",((Map<?,?>)((List<?>)noSales.get("itens")).get(0)).get("faixa"));
        assertEquals(1,((List<?>)sales.get("porMes")).size());
    }

    @Test void withoutActiveImportReturnsVisibleZeroMetrics() {
        DashboardImportService imports=mock(DashboardImportService.class);when(imports.activeBatch()).thenReturn(Optional.empty());
        var result=service(imports).dashboard(null,null,null,null);
        assertEquals("EMPTY",((Map<?,?>)result.get("importacao")).get("status"));
        assertEquals(0L,((Map<?,?>)result.get("snapshotEstoque")).get("itens"));
        assertEquals(java.math.BigDecimal.ZERO,((Map<?,?>)result.get("vendas")).get("faturamento"));
        assertEquals(0,((Map<?,?>)result.get("ocorrencias")).get("total"));
        assertEquals(0L,((Map<?,?>)result.get("operacional")).get("lotesEmAberto"));
    }

    @Test void combinesBootstrapRowsWithSiteRecordsCreatedAfterActivation() throws Exception {
        DashboardImportService imports=mock(DashboardImportService.class);DashboardImport batch=new DashboardImport();batch.id=UUID.randomUUID();batch.fileName="bootstrap.ods";batch.status="ACTIVE";batch.activatedAt=java.time.LocalDateTime.of(2025,1,1,0,0);batch.payload=mapper.readTree("{\"LotesVenda\":[],\"LotesReenvio\":[],\"LotesTransferencia\":[],\"Ocorrencias\":[],\"Itens\":[],\"Produtos\":[]}");when(imports.activeBatch()).thenReturn(Optional.of(batch));
        SaleLotRepository sales=mock(SaleLotRepository.class);SaleLot lot=new SaleLot();lot.id=8L;lot.barcode="VENDA-8";lot.status="bipado";lot.createdAt=java.time.LocalDateTime.of(2025,1,2,9,0);lot.bipadoAt=java.time.LocalDateTime.of(2025,1,2,10,0);lot.pedidosJson=mapper.readTree("{\"PED-8\":[{\"sku\":\"SKU8\",\"produto\":\"Produto 8\",\"qtd\":2,\"valor\":45,\"uf\":\"SP\"}]}");when(sales.findByCreatedAtAfter(batch.activatedAt)).thenReturn(List.of(lot));
        OccurrenceRepository occurrences=mock(OccurrenceRepository.class);br.com.bymed.logistica.occurrence.Occurrence occurrence=new br.com.bymed.logistica.occurrence.Occurrence();occurrence.id=9L;occurrence.createdAt=java.time.LocalDateTime.of(2025,1,3,9,0);occurrence.tipo="Avaria";occurrence.status="ABERTA";when(occurrences.findByCreatedAtAfter(batch.activatedAt)).thenReturn(List.of(occurrence));
        ItemRepository items=mock(ItemRepository.class);var liveItem=mock(ItemRepository.DashboardRow.class);when(liveItem.getId()).thenReturn(2L);when(liveItem.getNome()).thenReturn("Item atual");when(liveItem.getAtivo()).thenReturn(true);when(liveItem.getQuantidadeEstoque()).thenReturn(new java.math.BigDecimal("4"));when(liveItem.getQuantidadeReservada()).thenReturn(java.math.BigDecimal.ONE);when(liveItem.getEstoqueMinimo()).thenReturn(java.math.BigDecimal.ONE);when(liveItem.getLimiteCriticoPct()).thenReturn(java.math.BigDecimal.ZERO);when(liveItem.getLimiteBomPct()).thenReturn(new java.math.BigDecimal("70"));when(items.findDashboardRowsByAtivoTrue()).thenReturn(List.of(liveItem));
        var service=new DashboardSnapshotAnalyticsService(imports,sales,mock(ReshipmentLotRepository.class),mock(TransferLotRepository.class),occurrences,items,mock(ProductRepository.class),mapper);
        var result=service.dashboard(LocalDate.of(2025,1,1),LocalDate.of(2025,12,31),null,null);
        Map<?,?> salesData=(Map<?,?>)result.get("vendas");assertEquals(1,salesData.get("pedidosEnviados"));assertEquals(45,((java.math.BigDecimal)salesData.get("faturamento")).intValue());
        assertEquals(1,((Map<?,?>)result.get("ocorrencias")).get("total"));assertEquals(1L,((Map<?,?>)((Map<?,?>)result.get("operacional")).get("estoque")).get("bons"));
    }
}
