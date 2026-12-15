package br.com.bymed.logistica.entry;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Representa os dados de entrada recebidos para a operação de `NFEntry`.
 */
public record NFEntryRequest(
        @NotNull(message = "Item obrigatório.")
        Long itemId,

        @NotBlank(message = "Número da NF obrigatório.")
        String numeroNf,

        String chaveNf,

        @NotNull(message = "Quantidade obrigatória.")
        @DecimalMin(value = "0.001", message = "Quantidade deve ser maior que zero.")
        BigDecimal quantidade,

        String fornecedor,

        LocalDate dataRecebida
) {}
