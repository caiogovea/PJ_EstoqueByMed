
package br.com.bymed.logistica.item;

import java.math.BigDecimal;

public record ItemRequest(
        String nome,
        Long categoriaId,
        String letras,
        BigDecimal valorComercial,
        String imagemUrl,
        BigDecimal estoqueMinimo,
        String especificacao,
        BigDecimal custoMontagem,
        BigDecimal limiteCriticoPct,
        BigDecimal limiteBomPct
) {
}
