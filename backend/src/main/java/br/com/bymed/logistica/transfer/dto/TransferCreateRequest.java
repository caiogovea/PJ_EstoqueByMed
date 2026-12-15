package br.com.bymed.logistica.transfer.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Representa os dados de entrada recebidos para a operação de `TransferCreate`.
 */
public record TransferCreateRequest(
        @NotBlank(message = "Informe o setor de destino.") @JsonProperty("setor_destino") String setorDestino,

        @NotBlank(message = "Informe o solicitante.") String solicitante,

        String observacao,

        @NotNull(message = "Informe os produtos da transferência.") @JsonProperty("produtos_json") JsonNode produtosJson) {
}