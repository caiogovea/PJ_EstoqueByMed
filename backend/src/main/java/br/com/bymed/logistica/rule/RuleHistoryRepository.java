package br.com.bymed.logistica.rule;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RuleHistoryRepository extends JpaRepository<RuleHistory, Long> {
    List<RuleHistory> findByRegraIdOrderByCreatedAtDesc(Long regraId);
    List<RuleHistory> findByUserIdOrderByCreatedAtDesc(Long userId);
}
