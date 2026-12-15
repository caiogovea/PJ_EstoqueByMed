package br.com.bymed.logistica.dashboard.imports;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifica o comportamento de `WorkbookSnapshotParserTest` e protege os fluxos cobertos por esta suíte.
 */
class WorkbookSnapshotParserTest {
    private final ObjectMapper mapper=new ObjectMapper();
    private final WorkbookSnapshotParser parser=new WorkbookSnapshotParser(mapper);

    @Test void validWorkbookPreviewsEveryExpectedSheet() throws Exception {
        var parsed=parser.parse(workbook(true,false,false,false,false,false),"export.xlsx");
        assertTrue(parsed.report().path("valid").asBoolean());
        assertEquals(6,parsed.payload().size());
        assertEquals(6,parsed.report().path("rowsValid").asInt());
    }
    @Test void missingRequiredSheetIsInvalid() throws Exception {
        var parsed=parser.parse(workbook(false,false,false,false,false,false),"export.xlsx");
        assertFalse(parsed.report().path("valid").asBoolean());
        assertTrue(parsed.report().path("errors").toString().contains("Produtos"));
    }
    @Test void malformedJsonAndDuplicateIdsAreReportedAsInvalidRows() throws Exception {
        var parsed=parser.parse(workbook(true,true,true,false,false,false),"export.xlsx");
        assertFalse(parsed.report().path("valid").asBoolean());
        assertEquals(2,parsed.report().path("LotesVenda").path("ignored").asInt());
        assertTrue(parsed.report().path("errors").toString().contains("JSON malformado"));
    }

    @Test void invalidRowDateIsRejected() throws Exception {
        var parsed=parser.parse(workbook(true,false,false,true,false,false),"export.xlsx");
        assertFalse(parsed.report().path("valid").asBoolean());
        assertTrue(parsed.report().path("errors").toString().contains("data inválida"));
    }

    @Test void validOdsWorkbookIsParsed() throws Exception {
        String[] names={"LotesVenda","LotesReenvio","LotesTransferencia","Ocorrencias","Itens","Produtos"};
        Map<String,String[]> cols=Map.of(
            "LotesVenda",new String[]{"id","barcode","pedidos_json","itens_json","status","created_at"},
            "LotesReenvio",new String[]{"id","barcode","pedido_numero","itens_json","status","created_at"},
            "LotesTransferencia",new String[]{"id","barcode","itens_json","setor_destino","status","created_at"},
            "Ocorrencias",new String[]{"id","pedido_numero","produto","tipo","status"},
            "Itens",new String[]{"id","nome","codigo_interno","estoque_minimo","qtd_estoque","qtd_reservada","limite_critico_pct","limite_bom_pct","ativo"},
            "Produtos",new String[]{"","nome","sku_ecommerce","ativo"});
        StringBuilder xml=new StringBuilder("<office:document-content xmlns:office=\"urn:oasis:names:tc:opendocument:xmlns:office:1.0\" xmlns:table=\"urn:oasis:names:tc:opendocument:xmlns:table:1.0\" xmlns:text=\"urn:oasis:names:tc:opendocument:xmlns:text:1.0\"><office:body><office:spreadsheet>");
        for(String name:names){xml.append("<table:table table:name=\"").append(name).append("\"><table:table-row>");for(String h:cols.get(name))cell(xml,h);xml.append("<table:table-cell table:number-columns-repeated=\"2000\"/></table:table-row><table:table-row>");for(String h:cols.get(name))cell(xml,value(h));xml.append("<table:table-cell table:number-columns-repeated=\"2000\"/></table:table-row></table:table>");}
        xml.append("</office:spreadsheet></office:body></office:document-content>");ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(ZipOutputStream zip=new ZipOutputStream(bytes)){zip.putNextEntry(new ZipEntry("mimetype"));zip.write("application/vnd.oasis.opendocument.spreadsheet".getBytes(StandardCharsets.UTF_8));zip.closeEntry();zip.putNextEntry(new ZipEntry("content.xml"));zip.write(xml.toString().getBytes(StandardCharsets.UTF_8));zip.closeEntry();}
        var result=parser.parse(bytes.toByteArray(),"export.ods");assertTrue(result.report().path("valid").asBoolean(),result.report().toString());assertEquals(6,result.report().path("rowsValid").asInt());assertEquals("true",result.payload().path("Itens").get(0).path("ativo").asText());assertEquals("true",result.payload().path("Produtos").get(0).path("ativo").asText());
    }
    private void cell(StringBuilder xml,String text){xml.append("<table:table-cell office:value-type=\"string\"><text:p>").append(text).append("</text:p></table:table-cell>");}
    private String value(String header){return switch(header){case "id",""->"1";case "barcode"->"BC-1";case "pedidos_json"->"{}";case "itens_json"->"[]";case "status"->"bipado";case "created_at"->"2026-02-01T12:00:00";case "pedido_numero"->"P-1";case "produto","nome"->"Produto";case "tipo"->"Avaria";case "codigo_interno"->"IT-1";case "qtd_estoque"->"10";case "qtd_reservada"->"2";case "estoque_minimo"->"2";case "limite_critico_pct"->"30";case "limite_bom_pct"->"70";case "setor_destino"->"Expedição";case "sku_ecommerce"->"SKU-1";case "ativo"->"VERDADEIRO";default->"";};}

    @Test void invalidRequiredHeaderAndIncompleteRowsAreReported() throws Exception {
        var badHeader=parser.parse(workbook(true,false,false,false,true,false),"export.xlsx");
        assertFalse(badHeader.report().path("valid").asBoolean());
        assertTrue(badHeader.report().path("errors").toString().contains("colunas obrigatórias"));
        var incomplete=parser.parse(workbook(true,false,false,false,false,true),"export.xlsx");
        assertFalse(incomplete.report().path("valid").asBoolean());
        assertTrue(incomplete.report().path("LotesReenvio").path("ignored").asInt()>0);
    }

    private byte[] workbook(boolean allSheets,boolean malformed,boolean duplicate,boolean invalidDate,boolean badHeader,boolean incomplete) throws Exception {
        try(Workbook wb=new XSSFWorkbook();ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            Map<String,String[]> fields=new LinkedHashMap<>();
            fields.put("LotesVenda",new String[]{"id","barcode","pedidos_json","itens_json","status","created_at","bipado_at"});
            fields.put("LotesReenvio",new String[]{"id","barcode","pedido_numero","itens_json","status","created_at"});
            fields.put("LotesTransferencia",new String[]{"id","barcode","itens_json","setor_destino","status","created_at"});
            fields.put("Ocorrencias",new String[]{"id","pedido_numero","produto","tipo","status"});
            fields.put("Itens",new String[]{"id","nome","codigo_interno","estoque_minimo","qtd_estoque","qtd_reservada","limite_critico_pct","limite_bom_pct","ativo"});
            fields.put("Produtos",new String[]{"id","nome","sku_ecommerce","ativo"});
            for(var entry:fields.entrySet()) { if(!allSheets&&entry.getKey().equals("Produtos"))continue; Sheet sh=wb.createSheet(entry.getKey());Row header=sh.createRow(0);for(int c=0;c<entry.getValue().length;c++){String h=entry.getValue()[c];if(badHeader&&entry.getKey().equals("LotesVenda")&&h.equals("pedidos_json"))h="unknown_column";header.createCell(c).setCellValue(h);}
                Row row=sh.createRow(1);for(int c=0;c<entry.getValue().length;c++){String h=entry.getValue()[c];String value=switch(h){case "id"->"1";case "barcode"->incomplete&&entry.getKey().equals("LotesReenvio")?"":"BC-1";case "pedidos_json"->malformed?"{bad":"{}";case "itens_json"->"[]";case "status"->"bipado";case "created_at"->invalidDate?"not-a-date":"2026-02-01T12:00:00";case "pedido_numero"->"P-1";case "produto","nome"->"Produto";case "tipo"->"Avaria";case "codigo_interno"->"IT-1";case "qtd_estoque"->"10";case "qtd_reservada"->"2";case "estoque_minimo"->"2";case "limite_critico_pct"->"30";case "limite_bom_pct"->"70";case "setor_destino"->"Expedição";case "sku_ecommerce"->"SKU-1";case "ativo"->"true";default->"";};row.createCell(c).setCellValue(value);}
                if(duplicate&&entry.getKey().equals("LotesVenda")){Row row2=sh.createRow(2);for(int c=0;c<entry.getValue().length;c++)row2.createCell(c).setCellValue(row.getCell(c).getStringCellValue());}
            }
            wb.write(out);return out.toByteArray();
        }
    }
}
