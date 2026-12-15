package br.com.bymed.logistica.movement.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Representa os dados de entrada recebidos para a operação de `ManualEntry`.
 */
public record ManualEntryRequest(
    @JsonProperty("item_id") Long itemId,
    String codigo,

    @NotBlank(message = "Informe a classe da entrada (Retorno, Avaria ou Inclusao).")
    String classe,

    @NotNull(message = "Informe a quantidade.")
    @DecimalMin(value = "0.001", message = "A quantidade deve ser maior que zero.")
    BigDecimal quantidade,

    @JsonProperty("pedido_numero") String pedidoNumero,
    String motivo
) {}
