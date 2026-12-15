package br.com.bymed.logistica.entry;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Representa os dados de saída da operação de `NFEntry`.
 */
public record NFEntryResponse(
        Long id,
        Long itemId,
        String codigoInterno,
        String nomeItem,
        String numeroNf,
        String chaveNf,
        BigDecimal quantidade,
        String fornecedor,
        LocalDate dataRecebida,
        LocalDateTime createdAt,
        Boolean estornada
) {
    public static NFEntryResponse from(NFEntry entry) {
        return new NFEntryResponse(
                entry.id,
                entry.item.id,
                entry.codigoInterno,
                entry.item.nome,
                entry.numeroNf,
                entry.chaveNf,
                entry.quantidade,
                entry.fornecedor,
                entry.dataRecebida,
                entry.createdAt,
                entry.estornada
        );
    }
}
