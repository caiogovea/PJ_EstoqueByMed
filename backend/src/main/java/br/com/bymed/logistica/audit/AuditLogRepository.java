package br.com.bymed.logistica.audit;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

/**
 * Define as consultas de persistência do domínio de `AuditLog`.
 */
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    List<AuditLog> findAllByOrderByTimestampDesc();
    List<AuditLog> findByUsuarioIgnoreCaseOrderByTimestampDesc(String usuario);
    List<AuditLog> findByAcaoIgnoreCaseOrderByTimestampDesc(String acao);
}
