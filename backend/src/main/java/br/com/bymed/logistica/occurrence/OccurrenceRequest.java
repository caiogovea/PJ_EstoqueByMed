package br.com.bymed.logistica.occurrence;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Representa os dados de entrada recebidos para a operação de `Occurrence`.
 */
public record OccurrenceRequest(
    @Size(max = 2048) @JsonProperty("link_ticket") String linkTicket,
    @NotBlank(message = "Informe o número do pedido.") @Size(max = 100) @JsonProperty("pedido_numero") String pedidoNumero,
    @NotBlank(message = "Informe o produto.") @Size(max = 200) String produto,
    @NotBlank(message = "Informe o tipo da ocorrência.") @Size(max = 100) String tipo,
    String descricao,
    @JsonProperty("precisa_devolucao") Boolean precisaDevolucao,
    @Size(max = 200) @JsonProperty("rastreio_devolucao") String rastreioDevolucao,
    @DecimalMin(value = "0.00") @JsonProperty("custo_devolucao") BigDecimal custoDevolucao,
    @Size(max = 120) @JsonProperty("codigo_reenvio") String codigoReenvio,
    @DecimalMin(value = "0.00") @JsonProperty("custo_reenvio") BigDecimal custoReenvio,
    @JsonProperty("sla_dias") Integer slaDias
) {}
