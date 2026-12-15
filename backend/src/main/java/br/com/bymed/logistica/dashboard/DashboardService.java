package br.com.bymed.logistica.dashboard;

import br.com.bymed.logistica.item.Item;
import br.com.bymed.logistica.item.ItemRepository;
import br.com.bymed.logistica.movement.Movement;
import br.com.bymed.logistica.movement.MovementRepository;
import br.com.bymed.logistica.product.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Implementa as regras de negócio relacionadas a `Dashboard`.
 */
@Service
public class DashboardService {
    private final ItemRepository itemRepository;
    private final ProductRepository productRepository;
    private final MovementRepository movementRepository;

    public DashboardService(
        ItemRepository itemRepository,
        ProductRepository productRepository,
        MovementRepository movementRepository
    ) {
        this.itemRepository = itemRepository;
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
    }

    @Transactional(readOnly = true)
    public DashboardResponse consultar() {
        List<Item> itens = itemRepository.findByAtivoTrue();

        BigDecimal estoqueFisico = BigDecimal.ZERO;
        BigDecimal estoqueDisponivel = BigDecimal.ZERO;
        BigDecimal estoqueReservado = BigDecimal.ZERO;
        BigDecimal estoqueDefeituoso = BigDecimal.ZERO;

        long itensCriticos = 0;
        long itensAbaixoMinimo = 0;

        for (Item item : itens) {
            BigDecimal fisico = valor(item.quantidadeEstoque);
            BigDecimal reservado = valor(item.quantidadeReservada);
            BigDecimal defeituoso = valor(item.quantidadeDefeito);
            BigDecimal minimo = valor(item.estoqueMinimo);
            BigDecimal disponivel = fisico.subtract(reservado);

            estoqueFisico = estoqueFisico.add(fisico);
            estoqueDisponivel = estoqueDisponivel.add(disponivel);
            estoqueReservado = estoqueReservado.add(reservado);
            estoqueDefeituoso = estoqueDefeituoso.add(defeituoso);

            if (disponivel.compareTo(BigDecimal.ZERO) <= 0) {
                itensCriticos++;
            }
            if (disponivel.compareTo(minimo) <= 0) {
                itensAbaixoMinimo++;
            }
        }

        List<DashboardResponse.MovementSummary> recentes =
            movementRepository.findTop10ByEstornadaFalseOrderByCreatedAtDesc()
                .stream()
                .map(this::resumirMovimentacao)
                .toList();

        return new DashboardResponse(
            itens.size(),
            productRepository.countByAtivoTrue(),
            itensCriticos,
            itensAbaixoMinimo,
            estoqueFisico,
            estoqueDisponivel,
            estoqueReservado,
            estoqueDefeituoso,
            recentes
        );
    }

    private DashboardResponse.MovementSummary resumirMovimentacao(Movement movement) {
        return new DashboardResponse.MovementSummary(
            movement.id,
            movement.tipo,
            movement.classe,
            movement.barcode,
            movement.pedidoNumero,
            movement.setorDestino,
            movement.createdAt,
            Boolean.TRUE.equals(movement.estornada)
        );
    }

    private BigDecimal valor(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
