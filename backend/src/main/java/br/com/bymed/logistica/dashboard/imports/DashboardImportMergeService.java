package br.com.bymed.logistica.dashboard.imports;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Implementa as regras de negócio relacionadas a `DashboardImportMerge`.
 */
@Component
public class DashboardImportMergeService {
    private static final List<String> SHEETS=WorkbookSnapshotParser.SHEETS;
    private final ObjectMapper mapper;
    public DashboardImportMergeService(ObjectMapper mapper) { this.mapper=mapper; }

    public MergeResult merge(JsonNode previous, JsonNode incoming) {
        ObjectNode combined=previous!=null&&previous.isObject()?(ObjectNode)previous.deepCopy():mapper.createObjectNode();
        ObjectNode added=mapper.createObjectNode(),updated=mapper.createObjectNode(),duplicates=mapper.createObjectNode();
        int totalAdded=0,totalUpdated=0,totalDuplicates=0;
        for(String sheet:SHEETS) {
            ArrayNode rows=combined.withArray(sheet);
            Map<String,Integer> positions=new LinkedHashMap<>();
            for(int i=0;i<rows.size();i++) positions.put(identity(sheet,rows.get(i)),i);
            int sheetAdded=0,sheetUpdated=0,sheetDuplicates=0;
            JsonNode source=incoming==null?null:incoming.path(sheet);
            if(source!=null&&source.isArray()) for(JsonNode row:source) {
                String key=identity(sheet,row);Integer existing=positions.get(key);
                if(existing==null) { positions.put(key,rows.size());rows.add(row.deepCopy());sheetAdded++; }
                else if(rows.get(existing).equals(row)) sheetDuplicates++;
                else { rows.set(existing,row.deepCopy());sheetUpdated++; }
            }
            added.put(sheet,sheetAdded);updated.put(sheet,sheetUpdated);duplicates.put(sheet,sheetDuplicates);
            totalAdded+=sheetAdded;totalUpdated+=sheetUpdated;totalDuplicates+=sheetDuplicates;
        }
        ObjectNode summary=mapper.createObjectNode();summary.set("addedBySheet",added);summary.set("updatedBySheet",updated);summary.set("duplicatesBySheet",duplicates);
        summary.put("added",totalAdded);summary.put("updated",totalUpdated);summary.put("duplicatesSkipped",totalDuplicates);
        return new MergeResult(combined,added,summary);
    }

    private String identity(String sheet,JsonNode row) {
        String id=text(row,"id");if(!id.isBlank())return "id:"+id;
        String barcode=text(row,"barcode");if(!barcode.isBlank())return "barcode:"+barcode;
        if(sheet.equals("Ocorrencias")) {
            String order=text(row,"pedido_numero"),product=text(row,"produto"),type=text(row,"tipo");
            String ticket=text(row,"link_ticket"),created=text(row,"created_at");
            if(!ticket.isBlank())return "ticket:"+ticket;
            if(!order.isBlank()&&!product.isBlank()&&!type.isBlank())return "occurrence:"+order+"|"+product+"|"+type+"|"+created;
        }
        return "row:"+row.toString();
    }
    private String text(JsonNode row,String key) { JsonNode value=row.path(key);return value.isMissingNode()||value.isNull()?"":value.asText("").trim(); }
    /**
     * Transporta os dados de `MergeResult` como um valor imutável.
     */
    public record MergeResult(JsonNode payload,ObjectNode addedBySheet,ObjectNode summary) {}
}
