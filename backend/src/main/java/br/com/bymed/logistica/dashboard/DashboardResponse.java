package br.com.bymed.logistica.dashboard;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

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
