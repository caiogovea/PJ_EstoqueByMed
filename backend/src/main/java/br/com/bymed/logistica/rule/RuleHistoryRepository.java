package br.com.bymed.logistica.rule;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

/**
 * Define as consultas de persistência do domínio de `RuleHistory`.
 */
public interface RuleHistoryRepository extends JpaRepository<RuleHistory, Long> {
    List<RuleHistory> findByRegraIdOrderByCreatedAtDesc(Long regraId);
}
