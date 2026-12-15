package br.com.bymed.logistica.audit;

import org.springframework.stereotype.Service;
import java.util.List;

/**
 * Implementa as regras de negócio relacionadas a `AuditLog`.
 */
@Service
public class AuditLogService {
    private final AuditLogRepository repository;

    public AuditLogService(AuditLogRepository repository) {
        this.repository = repository;
    }

    public List<AuditLog> listar(String usuario, String acao) {
        if (usuario != null && !usuario.isBlank()) {
            return repository.findByUsuarioIgnoreCaseOrderByTimestampDesc(usuario);
        }
        if (acao != null && !acao.isBlank()) {
            return repository.findByAcaoIgnoreCaseOrderByTimestampDesc(acao);
        }
        return repository.findAllByOrderByTimestampDesc();
    }
}
