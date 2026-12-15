package br.com.bymed.logistica.dashboard.imports;

import br.com.bymed.logistica.security.CurrentUserContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import com.fasterxml.jackson.databind.node.ObjectNode;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.argThat;
import java.util.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

/**
 * Verifica o comportamento de `DashboardImportServiceTest` e protege os fluxos cobertos por esta suíte.
 */
class DashboardImportServiceTest {
    @Test void activationSupersedesPreviousSnapshotAtomicallyAndRejectsFailedPreview() {
        DashboardImportRepository repo=mock(DashboardImportRepository.class);JdbcTemplate jdbc=mock(JdbcTemplate.class);ObjectMapper mapper=new ObjectMapper();DashboardImportService service=new DashboardImportService(repo,mock(WorkbookSnapshotParser.class),mock(CurrentUserContext.class),mapper,jdbc,new DashboardImportMergeService(mapper));
        UUID id=UUID.randomUUID();DashboardImport next=new DashboardImport();next.id=id;next.status="VALIDATED";next.payload=new ObjectMapper().createObjectNode();
        DashboardImport old=new DashboardImport();old.status="ACTIVE";old.active=true;
        when(repo.findById(id)).thenReturn(Optional.of(next));when(repo.findFirstByActiveTrue()).thenReturn(Optional.of(old));
        service.activate(id);
        assertFalse(old.active);assertEquals("SUPERSEDED",old.status);assertTrue(next.active);assertEquals("ACTIVE",next.status);assertNotNull(next.activatedAt);
        verify(repo).saveAndFlush(old);verify(repo).saveAndFlush(next);
        UUID failedId=UUID.randomUUID();DashboardImport failed=new DashboardImport();failed.id=failedId;failed.status="FAILED";
        when(repo.findById(failedId)).thenReturn(Optional.of(failed));
        assertThrows(IllegalStateException.class,()->service.activate(failedId));
        assertTrue(old.active==false);assertTrue(next.active);verify(repo,never()).saveAndFlush(failed);verify(repo,times(1)).saveAndFlush(next);
    }

    @Test void repeatedWholeFileCreatesNewAuditIdAndDoesNotMergeRows() throws Exception {
        DashboardImportRepository repo=mock(DashboardImportRepository.class);WorkbookSnapshotParser parser=mock(WorkbookSnapshotParser.class);CurrentUserContext current=mock(CurrentUserContext.class);ObjectMapper mapper=new ObjectMapper();
        ObjectNode report=mapper.createObjectNode();report.put("valid",true);report.put("rowsRead",1);report.put("rowsValid",1);report.put("rowsIgnored",0);ObjectNode payload=mapper.createObjectNode();payload.putArray("LotesVenda").addObject();ObjectNode counts=mapper.createObjectNode();counts.put("LotesVenda",1);
        when(parser.parse(any(),eq("reexport.xlsx"))).thenReturn(new WorkbookSnapshotParser.Parsed(payload,report,counts));when(current.requireUsername()).thenReturn("admin");when(repo.existsByFileSha256(any())).thenReturn(true);
        DashboardImportService service=new DashboardImportService(repo,parser,current,mapper,mock(JdbcTemplate.class),new DashboardImportMergeService(mapper));MockMultipartFile file=new MockMultipartFile("file","reexport.xlsx","application/octet-stream",new byte[]{1,2,3});
        Map<String,Object> first=service.preview(file),second=service.preview(file);
        assertEquals(true,first.get("sameFilePreviouslyImported"));assertEquals(true,second.get("sameFilePreviouslyImported"));assertNotEquals(first.get("id"),second.get("id"));verify(repo,times(2)).save(any(DashboardImport.class));verify(repo,never()).findFirstByActiveTrue();
    }

    @Test void processingFailureIsAuditedAndLeavesActiveSnapshotUntouched() throws Exception {
        DashboardImportRepository repo=mock(DashboardImportRepository.class);WorkbookSnapshotParser parser=mock(WorkbookSnapshotParser.class);CurrentUserContext current=mock(CurrentUserContext.class);ObjectMapper mapper=new ObjectMapper();
        ObjectNode report=mapper.createObjectNode();report.put("valid",false);report.put("rowsRead",1);report.put("rowsValid",0);report.put("rowsIgnored",1);report.putArray("errors").add("Aba inválida");
        when(parser.parse(any(),any())).thenReturn(new WorkbookSnapshotParser.Parsed(mapper.createObjectNode(),report,mapper.createObjectNode()));when(current.requireUsername()).thenReturn("admin");
        DashboardImportService service=new DashboardImportService(repo,parser,current,mapper,mock(JdbcTemplate.class),new DashboardImportMergeService(mapper));Map<String,Object> preview=service.preview(new MockMultipartFile("file","bad.xlsx","application/octet-stream",new byte[]{4,5}));
        assertEquals("FAILED",preview.get("status"));assertEquals(false,preview.get("active"));verify(repo).save(argThat(batch->batch.status.equals("FAILED")&&!batch.active&&batch.payload==null));verify(repo,never()).findFirstByActiveTrue();
    }

    @Test void activationAddsOnlyNewRowsAndUpdatesChangedRowsWithoutMovingInitialCutoff() throws Exception {
        ObjectMapper mapper=new ObjectMapper();DashboardImportRepository repo=mock(DashboardImportRepository.class);JdbcTemplate jdbc=mock(JdbcTemplate.class);
        DashboardImport old=new DashboardImport();old.status="ACTIVE";old.active=true;old.activatedAt=java.time.LocalDateTime.of(2026,1,2,0,0);old.dataCutoffAt=old.activatedAt;old.payload=mapper.readTree("{\"LotesVenda\":[{\"id\":1,\"barcode\":\"V-1\",\"status\":\"reservado\"}],\"LotesReenvio\":[],\"LotesTransferencia\":[],\"Ocorrencias\":[],\"Itens\":[],\"Produtos\":[]}");
        DashboardImport next=new DashboardImport();next.id=UUID.randomUUID();next.status="VALIDATED";next.payload=mapper.readTree("{\"LotesVenda\":[{\"id\":1,\"barcode\":\"V-1\",\"status\":\"bipado\"},{\"id\":2,\"barcode\":\"V-2\",\"status\":\"reservado\"}],\"LotesReenvio\":[],\"LotesTransferencia\":[],\"Ocorrencias\":[],\"Itens\":[],\"Produtos\":[]}");next.report=mapper.createObjectNode();next.rowCounts=mapper.createObjectNode();
        when(repo.findById(next.id)).thenReturn(Optional.of(next));when(repo.findFirstByActiveTrue()).thenReturn(Optional.of(old));
        new DashboardImportService(repo,mock(WorkbookSnapshotParser.class),mock(CurrentUserContext.class),mapper,jdbc,new DashboardImportMergeService(mapper)).activate(next.id);
        assertEquals(2,next.payload.path("LotesVenda").size());assertEquals("bipado",next.payload.path("LotesVenda").get(0).path("status").asText());
        assertEquals(1,next.report.path("merge").path("updated").asInt());assertEquals(1,next.report.path("merge").path("added").asInt());
        assertEquals(old.activatedAt,next.dataCutoffAt);assertFalse(old.active);assertTrue(next.active);
    }
}
