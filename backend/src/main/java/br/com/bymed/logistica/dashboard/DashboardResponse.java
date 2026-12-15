package br.com.bymed.logistica.dashboard;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Representa os dados de saída da operação de `Dashboard`.
 */
public record DashboardResponse(
    long totalItens,
    long totalProdutos,
    long itensEstoqueCritico,
    long itensAbaixoMinimo,
    BigDecimal estoqueFisico,
    BigDecimal estoqueDisponivel,
    BigDecimal estoqueReservado,
    BigDecimal estoqueDefeituoso,
    List<MovementSummary> movimentacoesRecentes
) {
    /**
     * Transporta os dados de `MovementSummary` como um valor imutável.
     */
    public record MovementSummary(
        Long id,
        String tipo,
        String classe,
        String barcode,
        String pedidoNumero,
        String setorDestino,
        LocalDateTime data,
        boolean estornada
    ) {}
}
