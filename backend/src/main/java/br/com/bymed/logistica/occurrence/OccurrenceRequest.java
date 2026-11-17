package br.com.bymed.logistica.occurrence;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;

public record OccurrenceRequest(
    @JsonProperty("link_ticket") String linkTicket,
    @JsonProperty("pedido_numero") String pedidoNumero,
    String produto,
    @NotBlank String tipo,
    String descricao,
    @JsonProperty("precisa_devolucao") Boolean precisaDevolucao,
    @JsonProperty("rastreio_devolucao") String rastreioDevolucao,
    @JsonProperty("custo_devolucao") BigDecimal custoDevolucao,
    @JsonProperty("codigo_reenvio") String codigoReenvio,
    @JsonProperty("custo_reenvio") BigDecimal custoReenvio,
    @JsonProperty("sla_dias") Integer slaDias
) {}
