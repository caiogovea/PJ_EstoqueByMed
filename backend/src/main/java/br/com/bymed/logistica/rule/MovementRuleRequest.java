package br.com.bymed.logistica.rule;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record MovementRuleRequest(
    @NotBlank @JsonProperty("tipo_movimentacao") String tipoMovimentacao,
    String classe,
    @NotNull @JsonProperty("config_json") JsonNode configJson,
    Boolean ativa,
    String descricao
) {}
