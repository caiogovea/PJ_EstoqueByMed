package br.com.bymed.logistica.dashboard.imports;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.springframework.stereotype.Component;
import org.w3c.dom.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Encapsula os dados e o comportamento de `WorkbookSnapshotParser` no domínio da aplicação.
 */
@Component
public class WorkbookSnapshotParser {
    static final List<String> SHEETS = List.of("LotesVenda", "LotesReenvio", "LotesTransferencia", "Ocorrencias", "Itens", "Produtos");
    private static final Map<String, Set<String>> REQUIRED = Map.of(
        "LotesVenda", Set.of("barcode", "pedidos_json", "itens_json", "status", "created_at"),
        "LotesReenvio", Set.of("barcode", "pedido_numero", "itens_json", "status", "created_at"),
        "LotesTransferencia", Set.of("barcode", "itens_json", "setor_destino", "status", "created_at"),
        "Ocorrencias", Set.of("pedido_numero", "produto", "tipo", "status"),
        "Itens", Set.of("id", "nome", "codigo_interno", "estoque_minimo", "qtd_estoque", "qtd_reservada", "limite_critico_pct", "limite_bom_pct", "ativo"),
        "Produtos", Set.of("id", "nome", "sku_ecommerce", "ativo")
    );
    private static final Map<String, Set<String>> EXPECTED = Map.of(
        "LotesVenda", Set.of("id","barcode","pedidos_json","itens_json","status","created_at","created_by","bipado_at","bipado_por"),
        "LotesReenvio", Set.of("id","barcode","pedido_numero","motivo","itens_json","status","created_at","created_by","bipado_at","bipado_por"),
        "LotesTransferencia", Set.of("id","barcode","itens_json","setor_destino","solicitante","observacao","status","created_at","created_by","bipado_at","bipado_por"),
        "Ocorrencias", Set.of("id","link_ticket","pedido_numero","produto","tipo","descricao","precisa_devolucao","rastreio_devolucao","custo_devolucao","codigo_reenvio","custo_reenvio","status","sla_dias","user_id","created_at","updated_at"),
        "Itens", Set.of("id","nome","categoria_id","categoria_nome","codigo_interno","valor_comercial","imagem_url","estoque_minimo","entradas","saidas","qtd_estoque","qtd_defeito","qtd_reservada","especificacao","custo_montagem","ultima_movimentacao","ativo","created_at","created_by","limite_critico_pct","limite_bom_pct"),
        "Produtos", Set.of("id","nome","imagem_url","composto","componentes_json","montagem_json","sku_ecommerce","ativo","created_at","created_by")
    );
    private final ObjectMapper mapper;
    public WorkbookSnapshotParser(ObjectMapper mapper) { this.mapper = mapper; }

    public Parsed parse(byte[] bytes, String filename) throws IOException {
        if (bytes.length == 0 || bytes.length > 40 * 1024 * 1024) throw new IOException("Arquivo vazio ou acima do limite de 40 MB.");
        Map<String, List<List<String>>> grids;
        String lower = filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".xlsx")) {
            if (bytes.length < 4 || bytes[0] != 'P' || bytes[1] != 'K') throw new IOException("O conteúdo não corresponde a uma planilha XLSX válida.");
            grids = parseXlsx(bytes);
        } else if (lower.endsWith(".ods")) {
            if (bytes.length < 4 || bytes[0] != 'P' || bytes[1] != 'K') throw new IOException("O conteúdo não corresponde a uma planilha ODS válida.");
            grids = parseOds(bytes);
        } else throw new IOException("Formato não suportado. Envie XLSX ou ODS.");

        long parsedRows=SHEETS.stream().mapToLong(s->grids.getOrDefault(s,List.of()).size()).sum();
        if(parsedRows>500_001)throw new IOException("A planilha excede o limite total de linhas.");
        ObjectNode report = mapper.createObjectNode();
        ObjectNode counts = mapper.createObjectNode();
        ObjectNode payload = mapper.createObjectNode();
        ArrayNode errors = report.putArray("errors");
        ArrayNode warnings = report.putArray("warnings");
        boolean valid = true;
        for (String sheet : SHEETS) {
            List<List<String>> grid = grids.get(sheet);
            ObjectNode sheetReport = report.putObject(sheet);
            if (grid == null || grid.isEmpty()) {
                errors.add("A aba obrigatória '" + sheet + "' está ausente ou vazia."); valid = false;
                sheetReport.put("read", 0); sheetReport.put("valid", 0); sheetReport.put("ignored", 0);
                counts.put(sheet, 0); payload.putArray(sheet); continue;
            }
            List<String> headers = new ArrayList<>(grid.get(0).stream().map(String::trim).toList());
            if(sheet.equals("Produtos")&&!headers.isEmpty()&&headers.get(0).isBlank()
                &&headers.stream().noneMatch(h->key(h).equals(key("id")))
                &&headers.stream().anyMatch(h->key(h).equals(key("nome")))) {
                headers.set(0,"id");
                warnings.add("A primeira coluna sem cabeçalho da aba 'Produtos' foi reconhecida como 'id' pela posição e pelo cabeçalho 'nome'.");
            }
            Set<String> normalized = new HashSet<>();
            for (String h : headers) if (!h.isBlank() && !normalized.add(key(h))) { errors.add("A aba '"+sheet+"' contém cabeçalhos duplicados."); valid=false; }
            List<String> missing = REQUIRED.get(sheet).stream().filter(h -> !normalized.contains(key(h))).sorted().toList();
            ArrayNode absent = sheetReport.putArray("missingColumns"); EXPECTED.get(sheet).stream().filter(h -> !normalized.contains(key(h))).sorted().forEach(absent::add);
            ArrayNode missingRequired=sheetReport.putArray("missingRequiredColumns"); missing.forEach(missingRequired::add);
            if (!missing.isEmpty()) { errors.add("A aba '" + sheet + "' não contém colunas obrigatórias: " + String.join(", ", missing) + "."); valid = false; }
            ArrayNode rows = payload.putArray(sheet);
            int read = 0, accepted = 0, ignored = 0;
            Set<String> identities = new HashSet<>();
            for (int ri = 1; ri < grid.size(); ri++) {
                List<String> cells = grid.get(ri);
                if (cells.stream().allMatch(String::isBlank)) continue;
                read++;
                ObjectNode row = mapper.createObjectNode();
                for (int ci = 0; ci < headers.size(); ci++) {
                    String name = headers.get(ci);
                    if (!name.isBlank()) {
                        String value = ci < cells.size() ? cells.get(ci) : "";
                        if (Set.of("ativo", "composto", "precisa_devolucao").contains(key(name))) {
                            value = normalizeBoolean(value);
                        }
                        row.put(name, value);
                    }
                }
                String rowError = validateRow(sheet, row);
                if(rowError==null&&sheet.equals("Ocorrencias")){String sla=text(row,"sla_dias");try{if(!sla.isBlank()&&new java.math.BigDecimal(sla.replace(',','.')).signum()<0)warnings.add("Aba 'Ocorrencias', linha "+(ri+1)+": SLA negativo não será considerado no indicador.");}catch(Exception e){if(!sla.isBlank())warnings.add("Aba 'Ocorrencias', linha "+(ri+1)+": SLA inválido não será considerado no indicador.");}}
                String id = text(row, "id"), barcode=text(row,"barcode");
                if (!id.isBlank() && !identities.add("id:"+id)) rowError = "identificador duplicado";
                if (!barcode.isBlank() && !identities.add("barcode:"+barcode)) rowError = "barcode duplicado";
                if (rowError != null) {
                    ignored++;
                    errors.add("Aba '" + sheet + "', linha " + (ri + 1) + ": " + rowError + ".");
                    valid = false;
                } else { rows.add(row); accepted++; }
            }
            sheetReport.put("read", read); sheetReport.put("valid", accepted); sheetReport.put("ignored", ignored);
            counts.put(sheet, accepted);
        }
        report.put("valid", valid);
        report.put("rowsRead", Arrays.stream(SHEETS.toArray(String[]::new)).mapToInt(n -> report.path(n).path("read").asInt()).sum());
        report.put("rowsValid", Arrays.stream(SHEETS.toArray(String[]::new)).mapToInt(n -> report.path(n).path("valid").asInt()).sum());
        report.put("rowsIgnored", Arrays.stream(SHEETS.toArray(String[]::new)).mapToInt(n -> report.path(n).path("ignored").asInt()).sum());
        if (!grids.keySet().containsAll(SHEETS)) warnings.add("Abas adicionais foram ignoradas; somente as seis abas operacionais são armazenadas.");
        return new Parsed(payload, report, counts);
    }

    private String validateRow(String sheet, ObjectNode r) {
        if (sheet.equals("LotesVenda") || sheet.startsWith("Lotes")) {
            if (text(r, "barcode").isBlank()) return "barcode vazio";
            if(text(r,"status").isBlank()||text(r,"created_at").isBlank()) return "status ou created_at vazio";
            if(sheet.equals("LotesReenvio")&&text(r,"pedido_numero").isBlank()) return "pedido_numero vazio";
            if(sheet.equals("LotesTransferencia")&&text(r,"setor_destino").isBlank()) return "setor_destino vazio";
            for (String field : List.of("itens_json", "pedidos_json")) {
                if (r.has(field) && !r.path(field).asText().isBlank()) {
                    try { JsonNode parsed=mapper.readTree(r.path(field).asText()); if(field.equals("pedidos_json")&&!parsed.isObject())return "pedidos_json deve conter um objeto JSON"; if(field.equals("itens_json")&&!parsed.isArray())return "itens_json deve conter uma lista JSON"; }
                    catch(Exception e){return "JSON malformado em " + field;}
                }
            }
            for(String field:List.of("created_at","updated_at","bipado_at","ultima_movimentacao"))if(r.has(field)&&!r.path(field).asText().isBlank()&&!validDate(r.path(field).asText()))return "data inválida em "+field;
        }
        if (sheet.equals("Itens") && text(r, "id").isBlank()) return "id vazio";
        if (sheet.equals("Itens") && (text(r,"nome").isBlank()||text(r,"qtd_estoque").isBlank()||text(r,"qtd_reservada").isBlank()||text(r,"estoque_minimo").isBlank()||text(r,"limite_critico_pct").isBlank()||text(r,"limite_bom_pct").isBlank())) return "campos de quantidade, limites ou nome do item incompletos";
        if (sheet.equals("Produtos") && (text(r, "id").isBlank()||text(r,"nome").isBlank())) return "id ou nome do produto vazio";
        if (sheet.equals("Ocorrencias") && (text(r, "pedido_numero").isBlank() || text(r,"produto").isBlank() || text(r,"tipo").isBlank() || text(r,"status").isBlank())) return "pedido_numero, produto, tipo ou status vazio";
        for(String field:List.of("qtd_estoque","qtd_reservada","estoque_minimo","limite_critico_pct","limite_bom_pct","custo_devolucao","custo_reenvio")) if(r.has(field)&&!r.path(field).asText().isBlank()) try { if(new java.math.BigDecimal(r.path(field).asText().replace(',','.')).signum()<0)return "valor negativo inválido em "+field; } catch(Exception e){ return "valor numérico inválido em "+field; }
        if(sheet.equals("Itens")&&new java.math.BigDecimal(text(r,"limite_critico_pct")).compareTo(new java.math.BigDecimal(text(r,"limite_bom_pct")))>0)return "limite crítico superior ao limite de bom estoque";
        if(r.has("ativo")&&!Set.of("true","false").contains(text(r,"ativo").toLowerCase(Locale.ROOT))) return "valor booleano inválido em ativo";
        return null;
    }
    private String normalizeBoolean(String value) {
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "true", "1", "sim", "verdadeiro" -> "true";
            case "false", "0", "nao", "não", "falso" -> "false";
            default -> value.trim();
        };
    }
    private boolean validJson(String s) { try { mapper.readTree(s); return true; } catch (Exception e) { return false; } }
    private boolean validDate(String s) { try { java.time.LocalDateTime.parse(s.replace(' ', 'T')); return true; } catch(Exception e) { try { java.time.OffsetDateTime.parse(s.replace(' ', 'T')); return true; } catch(Exception ignored) { try { java.time.LocalDate.parse(s); return true; } catch(Exception ignoredDate) { return false; } } } }
    private String text(JsonNode r, String field) { return r.fieldNames().hasNext() ? r.properties().stream().filter(e -> key(e.getKey()).equals(key(field))).map(e -> e.getValue().asText()).findFirst().orElse("").trim() : ""; }
    private static String key(String s) { return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^A-Za-z0-9]", "").toLowerCase(Locale.ROOT); }

    private Map<String, List<List<String>>> parseXlsx(byte[] bytes) throws IOException {
        Map<String, List<List<String>>> out = new LinkedHashMap<>();
        ZipSecureFile.setMaxEntrySize(160L*1024*1024);
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            if(wb.getNumberOfSheets()>1000)throw new IOException("O arquivo possui abas em excesso.");
            DataFormatter fmt = new DataFormatter(Locale.ROOT);
            FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            for (int s = 0; s < wb.getNumberOfSheets(); s++) {
                Sheet sh = wb.getSheetAt(s); List<List<String>> rows = new ArrayList<>();
                if(!SHEETS.contains(sh.getSheetName())){out.put(sh.getSheetName(),rows);continue;}
                for (Row row : sh) {
                    if(row.getLastCellNum()>1000)throw new IOException("A planilha excede 1000 colunas.");
                    List<String> cells = new ArrayList<>(); int last = Math.max(row.getLastCellNum(), 0);
                    for (int c = 0; c < last; c++) {
                        Cell cell=row.getCell(c); String value=fmt.formatCellValue(cell,evaluator);
                        if(cell!=null && cell.getCellType()==CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) value=DateUtil.getLocalDateTime(cell.getNumericCellValue()).toString();
                        cells.add(value);
                    }
                    rows.add(cells);
                    if (rows.size() > 250_001) throw new IOException("A planilha excede 250 mil linhas por aba.");
                }
                out.put(sh.getSheetName(), rows);
            }
        } catch (RuntimeException e) { throw new IOException("Não foi possível ler a estrutura XLSX.", e); }
        return out;
    }

    private Map<String, List<List<String>>> parseOds(byte[] bytes) throws IOException {
        byte[] content = null;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) if (entry.getName().equals("content.xml")) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream(); byte[] chunk=new byte[8192];int size=0,n;
                while((n=zip.read(chunk))!=-1){size+=n;if(size>160*1024*1024)throw new IOException("Conteúdo ODS excede o limite permitido.");buffer.write(chunk,0,n);}
                content = buffer.toByteArray(); break;
            }
        }
        if (content == null) throw new IOException("ODS sem conteúdo de planilha.");
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance(); f.setNamespaceAware(true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setFeature("http://xml.org/sax/features/external-general-entities", false);
            f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            f.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, ""); f.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            Document doc = f.newDocumentBuilder().parse(new ByteArrayInputStream(content));
            NodeList tables = doc.getElementsByTagNameNS("*", "table"); Map<String,List<List<String>>> out = new LinkedHashMap<>();
            for (int t = 0; t < tables.getLength(); t++) {
                Element table = (Element) tables.item(t); String name = table.getAttributeNS("urn:oasis:names:tc:opendocument:xmlns:table:1.0", "name");
                if (name.isBlank()) continue;if(out.containsKey(name))throw new IOException("O arquivo contém abas duplicadas."); List<List<String>> rows = new ArrayList<>(); NodeList children = table.getChildNodes();
                if(!SHEETS.contains(name)){out.put(name,rows);continue;}
                for (int ri=0;ri<children.getLength();ri++) if (children.item(ri) instanceof Element re && "table-row".equals(re.getLocalName())) {
                    int repeats = Math.min(1000, integerAttr(re, "number-rows-repeated", 1));
                    List<String> cells = new ArrayList<>(); NodeList cs = re.getChildNodes(); long column=0;
                    for (int ci=0;ci<cs.getLength();ci++) if (cs.item(ci) instanceof Element ce && ("table-cell".equals(ce.getLocalName()) || "covered-table-cell".equals(ce.getLocalName()))) {
                        String value=cellText(ce); int repeated=Math.max(1,integerAttr(ce,"number-columns-repeated",1));
                        if(value.isBlank()) { column+=repeated; continue; }
                        if(column+repeated>1000) throw new IOException("ODS contém dados além do limite de 1000 colunas.");
                        while(cells.size()<column) cells.add("");
                        for(int k=0;k<repeated;k++) cells.add(value);
                        column+=repeated;
                    }
                    for(int k=0;k<repeats;k++) { rows.add(new ArrayList<>(cells)); if(rows.size()>250_001) throw new IOException("A planilha excede 250 mil linhas por aba."); }
                }
                out.put(name, rows);
            }
            return out;
        } catch (IOException e) { throw e; } catch (Exception e) { throw new IOException("Não foi possível ler a estrutura ODS.", e); }
    }
    private int integerAttr(Element e, String name, int fallback) { try { return Integer.parseInt(e.getAttributeNS("urn:oasis:names:tc:opendocument:xmlns:table:1.0", name)); } catch(Exception ex) { return fallback; } }
    private String cellText(Element cell) { String type=cell.getAttributeNS("urn:oasis:names:tc:opendocument:xmlns:office:1.0", "value-type");
        String val=cell.getAttributeNS("urn:oasis:names:tc:opendocument:xmlns:office:1.0", "value");
        if(type.equals("date")) { String date=cell.getAttributeNS("urn:oasis:names:tc:opendocument:xmlns:office:1.0", "date-value"); if(!date.isBlank()) return date; }
        if(type.equals("float")||type.equals("currency")||type.equals("percentage")) if(!val.isBlank()) return val;
        if(type.equals("boolean")) { String b=cell.getAttributeNS("urn:oasis:names:tc:opendocument:xmlns:office:1.0", "boolean-value"); if(!b.isBlank()) return b; }
        if(type.equals("string")) { String stringValue=cell.getAttributeNS("urn:oasis:names:tc:opendocument:xmlns:office:1.0", "string-value"); if(!stringValue.isBlank()) return stringValue; }
        NodeList ps=cell.getElementsByTagNameNS("*", "p"); StringBuilder out=new StringBuilder(); for(int i=0;i<ps.getLength();i++){ if(i>0)out.append('\n'); out.append(ps.item(i).getTextContent()); } return out.toString(); }
    /**
     * Transporta os dados de `Parsed` como um valor imutável.
     */
    public record Parsed(JsonNode payload, JsonNode report, JsonNode counts) {}
}
