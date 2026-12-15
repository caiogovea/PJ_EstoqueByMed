package br.com.bymed.logistica.item.dto;

import br.com.bymed.logistica.item.Item;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Representa os dados de saída da operação de `Item`.
 */
public record ItemResponse(
    Long id,
    String nome,
    Long categoriaId,
    String categoriaNome,
    String codigoInterno,
    BigDecimal valorComercial,
    String imagemUrl,
    BigDecimal estoqueMinimo,
    BigDecimal entradas,
    BigDecimal saidas,
    BigDecimal quantidadeEstoque,
    BigDecimal quantidadeDefeito,
    BigDecimal quantidadeReservada,
    BigDecimal estoqueDisponivel,
    String especificacao,
    BigDecimal custoMontagem,
    BigDecimal limiteCriticoPct,
    BigDecimal limiteBomPct,
    LocalDateTime ultimaMovimentacao,
    Boolean ativo,
    LocalDateTime createdAt
) {
    public static ItemResponse from(Item item) {
        return new ItemResponse(
            item.id,
            item.nome,
            item.categoria != null ? item.categoria.getId() : null,
            item.categoria != null ? item.categoria.getNome() : null,
            item.codigoInterno,
            item.valorComercial,
            item.imagemUrl,
            item.estoqueMinimo,
            item.entradas,
            item.saidas,
            item.quantidadeEstoque,
            item.quantidadeDefeito,
            item.quantidadeReservada,
            item.getEstoqueDisponivel(),
            item.especificacao,
            item.custoMontagem,
            item.limiteCriticoPct,
            item.limiteBomPct,
            item.ultimaMovimentacao,
            item.ativo,
            item.createdAt
        );
    }
}
