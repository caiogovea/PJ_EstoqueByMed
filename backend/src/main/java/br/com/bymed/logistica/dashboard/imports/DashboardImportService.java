package br.com.bymed.logistica.dashboard.imports;

import br.com.bymed.logistica.security.CurrentUserContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.Duration;
import java.util.*;

/**
 * Implementa as regras de negócio relacionadas a `DashboardImport`.
 */
@Service
public class DashboardImportService {
    private static final long ACTIVE_BATCH_CACHE_TTL_NANOS = Duration.ofMinutes(5).toNanos();

    private final DashboardImportRepository repo;
    private final WorkbookSnapshotParser parser;
    private final CurrentUserContext currentUser;
    private final ObjectMapper mapper;
    private final JdbcTemplate jdbc;
    private final DashboardImportMergeService mergeService;
    private volatile CachedActiveBatch activeBatchCache;

    private record CachedActiveBatch(Optional<DashboardImport> batch, long loadedAtNanos) {}
    public DashboardImportService(DashboardImportRepository repo, WorkbookSnapshotParser parser, CurrentUserContext currentUser, ObjectMapper mapper, JdbcTemplate jdbc, DashboardImportMergeService mergeService) {
        this.repo=repo; this.parser=parser; this.currentUser=currentUser; this.mapper=mapper; this.jdbc=jdbc; this.mergeService=mergeService;
    }

    @Transactional
    public Map<String,Object> preview(MultipartFile file) {
        String name = safeName(file.getOriginalFilename());
        DashboardImport batch = new DashboardImport(); batch.id=UUID.randomUUID(); batch.fileName=name;
        batch.createdAt=LocalDateTime.now(); batch.importedBy=currentUser.requireUsername();
        batch.status="FAILED"; batch.active=false;
        try {
            if(file.getSize()>40L*1024*1024) throw new IOException("Arquivo acima do limite de 40 MB.");
            byte[] bytes=file.getBytes(); batch.fileSha256=sha256(bytes);
            boolean repeated=repo.existsByFileSha256(batch.fileSha256);
            batch.duplicateContent=repeated;
            WorkbookSnapshotParser.Parsed parsed=parser.parse(bytes, name);
            batch.rowCounts=parsed.counts(); batch.report=parsed.report();
            boolean valid=parsed.report().path("valid").asBoolean(false);
            batch.status=valid?"VALIDATED":"FAILED";
            if(valid) batch.payload=parsed.payload();
            repo.save(batch);
            Map<String,Object> result=response(batch, parsed.report()); result.put("sameFilePreviouslyImported",repeated); return result;
        } catch (Exception e) {
            batch.fileSha256=batch.fileSha256==null?"0".repeat(64):batch.fileSha256;
            batch.rowCounts=mapper.createObjectNode();
            var report=mapper.createObjectNode(); report.put("valid",false); report.put("rowsRead",0); report.put("rowsValid",0); report.put("rowsIgnored",0);
            report.putArray("errors").add(safeMessage(e)); batch.report=report;
            repo.save(batch); return response(batch, report);
        }
    }

    @Transactional
    public Map<String,Object> activate(UUID id) {
        jdbc.execute("SELECT pg_advisory_xact_lock(782343, 1)");
        DashboardImport next=repo.findById(id).orElseThrow(()->new IllegalArgumentException("Prévia de importação não encontrada."));
        if(!"VALIDATED".equals(next.status) || next.payload==null) throw new IllegalStateException("Esta importação não foi validada e não pode ser ativada.");
        LocalDateTime now=LocalDateTime.now();
        Optional<DashboardImport> oldActive=repo.findFirstByActiveTrue();
        DashboardImport old=oldActive.orElse(null);
        DashboardImportMergeService.MergeResult merged=mergeService.merge(old==null?null:old.payload,next.payload);
        next.payload=merged.payload();next.rowCounts=merged.addedBySheet();
        var finalReport=next.report!=null&&next.report.isObject()?(com.fasterxml.jackson.databind.node.ObjectNode)next.report.deepCopy():mapper.createObjectNode();
        finalReport.set("merge",merged.summary());next.report=finalReport;
        next.dataCutoffAt=old==null?now:(old.dataCutoffAt!=null?old.dataCutoffAt:old.activatedAt);
        if(old!=null){old.active=false;old.status="SUPERSEDED";repo.saveAndFlush(old);}
        next.active=true; next.status="ACTIVE"; next.activatedAt=now; repo.saveAndFlush(next);
        activeBatchCache = null;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    activeBatchCache = null;
                }
            });
        }
        return metadata(next);
    }
    @Transactional(readOnly=true) public Map<String,Object> active() { return repo.findFirstByActiveTrue().map(this::metadata).orElse(Map.of("active",false,"status","EMPTY")); }
    @Transactional(readOnly=true) public List<Map<String,Object>> history() { return repo.findTop20ByOrderByCreatedAtDesc().stream().map(this::metadata).toList(); }
    @Transactional(readOnly=true)
    public Optional<DashboardImport> activeBatch() {
        long now = System.nanoTime();
        CachedActiveBatch cached = activeBatchCache;
        if (cached != null && now - cached.loadedAtNanos() < ACTIVE_BATCH_CACHE_TTL_NANOS) {
            return cached.batch();
        }
        synchronized (this) {
            cached = activeBatchCache;
            now = System.nanoTime();
            if (cached != null && now - cached.loadedAtNanos() < ACTIVE_BATCH_CACHE_TTL_NANOS) {
                return cached.batch();
            }
            Optional<DashboardImport> loaded = repo.findFirstByActiveTrue();
            activeBatchCache = new CachedActiveBatch(loaded, System.nanoTime());
            return loaded;
        }
    }
    private Map<String,Object> response(DashboardImport b, JsonNode report) { Map<String,Object> m=metadata(b);m.put("preview",report);return m; }
    private Map<String,Object> metadata(DashboardImport b) {
        Map<String,Object> m=new LinkedHashMap<>();m.put("id",b.id);m.put("status",b.status);m.put("active",b.active);m.put("fileName",b.fileName);m.put("createdAt",b.createdAt);m.put("activatedAt",b.activatedAt);m.put("dataCutoffAt",b.dataCutoffAt);m.put("rowCounts",b.rowCounts);m.put("report",b.report);m.put("sameFilePreviouslyImported",b.duplicateContent); return m;
    }
    private String safeName(String name) { if(name==null || name.isBlank()) return "arquivo-sem-nome"; String base=name.replace('\\','/');base=base.substring(base.lastIndexOf('/')+1).replaceAll("[\\r\\n\\p{Cntrl}]", "_");return base.substring(0,Math.min(base.length(),255)); }
    private String safeMessage(Exception e) { String s=e instanceof IOException?e.getMessage():"Arquivo inválido ou não foi possível processar a planilha."; if(s==null || s.isBlank()) return "Arquivo inválido ou não foi possível processar a planilha."; return s.length()>240?s.substring(0,240):s; }
    private String sha256(byte[] bytes) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
}
