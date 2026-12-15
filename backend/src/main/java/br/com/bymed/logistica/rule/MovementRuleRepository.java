package br.com.bymed.logistica.rule;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

/**
 * Define as consultas de persistência do domínio de `MovementRule`.
 */
public interface MovementRuleRepository extends JpaRepository<MovementRule, Long> {
    List<MovementRule> findByAtivaTrueOrderByVigenteDesdeDesc();
    List<MovementRule> findByTipoMovimentacaoIgnoreCaseAndAtivaTrue(String tipoMovimentacao);
}
