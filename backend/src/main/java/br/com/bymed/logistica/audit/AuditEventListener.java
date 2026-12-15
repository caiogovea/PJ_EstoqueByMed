package br.com.bymed.logistica.audit;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Encapsula os dados e o comportamento de `AuditEventListener` no domínio da aplicação.
 */
@Component
public class AuditEventListener {

    private final AuditLogger auditLogger;

    public AuditEventListener(AuditLogger auditLogger) {
        this.auditLogger = auditLogger;
    }

    @EventListener
    public void processar(AuditEvent event) {
        auditLogger.registrar(event.acao(), event.detalhes());
    }
}
