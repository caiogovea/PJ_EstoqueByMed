package br.com.bymed.logistica.inventory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;

public record InventoryRequest(
    @NotNull @JsonProperty("contagens_json") JsonNode contagensJson,
    @JsonProperty("ajustes_json") JsonNode ajustesJson,
    @JsonProperty("usuario_nome") String usuarioNome
) {}
