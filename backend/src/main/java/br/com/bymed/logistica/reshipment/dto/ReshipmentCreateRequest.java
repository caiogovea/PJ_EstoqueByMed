package br.com.bymed.logistica.reshipment.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Representa os dados de entrada recebidos para a operação de `ReshipmentCreate`.
 */
public record ReshipmentCreateRequest(

    @NotBlank(message = "Informe o número do pedido.")
    @JsonProperty("pedido_numero")
    String pedidoNumero,

    @NotBlank(message = "Informe o motivo do reenvio.")
    String motivo,

    @NotBlank(message = "Informe o nome do destinatário.")
    @JsonProperty("destinatario_nome")
    String destinatarioNome,

    @NotBlank(message = "Informe o endereço do destinatário.")
    @JsonProperty("destinatario_endereco")
    String destinatarioEndereco,

    @JsonProperty("produtos_json")
    JsonNode produtosJson,

    String codigo,

    String sku,

    BigDecimal quantidade
) {}