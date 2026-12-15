package br.com.bymed.logistica.dashboard.imports;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifica o comportamento de `DashboardImportMergeServiceTest` e protege os fluxos cobertos por esta suíte.
 */
class DashboardImportMergeServiceTest {
    @Test void skipsIdenticalRowsAndAddsNewRowsWithoutDuplicatingTheirIds() throws Exception {
        var mapper=new ObjectMapper();var merge=new DashboardImportMergeService(mapper);
        var previous=mapper.readTree("{\"LotesVenda\":[{\"id\":1,\"barcode\":\"A\",\"status\":\"bipado\"}],\"LotesReenvio\":[],\"LotesTransferencia\":[],\"Ocorrencias\":[],\"Itens\":[],\"Produtos\":[]}");
        var incoming=mapper.readTree("{\"LotesVenda\":[{\"id\":1,\"barcode\":\"A\",\"status\":\"bipado\"},{\"id\":2,\"barcode\":\"B\",\"status\":\"reservado\"}],\"LotesReenvio\":[],\"LotesTransferencia\":[],\"Ocorrencias\":[],\"Itens\":[],\"Produtos\":[]}");
        var result=merge.merge(previous,incoming);
        assertEquals(2,result.payload().path("LotesVenda").size());assertEquals(1,result.summary().path("duplicatesSkipped").asInt());assertEquals(1,result.summary().path("added").asInt());
    }

    @Test void updatesSameIdentityWhenStatusOrOtherFieldsChanged() throws Exception {
        var mapper=new ObjectMapper();var merge=new DashboardImportMergeService(mapper);
        var previous=mapper.readTree("{\"Ocorrencias\":[{\"id\":7,\"status\":\"ABERTA\"}]}");var incoming=mapper.readTree("{\"Ocorrencias\":[{\"id\":7,\"status\":\"CONCLUIDA\"}]}");
        var result=merge.merge(previous,incoming);
        assertEquals(1,result.payload().path("Ocorrencias").size());assertEquals("CONCLUIDA",result.payload().path("Ocorrencias").get(0).path("status").asText());assertEquals(1,result.summary().path("updated").asInt());
    }

    @Test void updatesLegacyOccurrenceWithoutIdUsingStableFields() throws Exception {
        var mapper=new ObjectMapper();var merge=new DashboardImportMergeService(mapper);
        var previous=mapper.readTree("{\"Ocorrencias\":[{\"pedido_numero\":\"P-1\",\"produto\":\"Produto\",\"tipo\":\"Avaria\",\"created_at\":\"2026-01-01\",\"status\":\"ABERTA\"}]}");
        var incoming=mapper.readTree("{\"Ocorrencias\":[{\"pedido_numero\":\"P-1\",\"produto\":\"Produto\",\"tipo\":\"Avaria\",\"created_at\":\"2026-01-01\",\"status\":\"CONCLUIDA\"}]}");
        var result=merge.merge(previous,incoming);
        assertEquals(1,result.payload().path("Ocorrencias").size());
        assertEquals("CONCLUIDA",result.payload().path("Ocorrencias").get(0).path("status").asText());
        assertEquals(1,result.summary().path("updated").asInt());
    }
}
