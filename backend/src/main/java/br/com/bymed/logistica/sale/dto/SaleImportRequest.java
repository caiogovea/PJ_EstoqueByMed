
package br.com.bymed.logistica.sale.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record SaleImportRequest(
    @NotEmpty(message = "Informe as linhas do arquivo.")
    List<JsonNode> rows
) {}
