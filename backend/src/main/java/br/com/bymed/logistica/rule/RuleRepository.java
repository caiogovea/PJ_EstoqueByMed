package br.com.bymed.logistica.rule;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RuleRepository extends JpaRepository<Rule, Long> {
    List<Rule> findByAtivaTrue();
    List<Rule> findByTipoMovimentacaoAndAtivaTrue(String tipoMovimentacao);
    List<Rule> findByClasseAndAtivaTrue(String classe);
}
