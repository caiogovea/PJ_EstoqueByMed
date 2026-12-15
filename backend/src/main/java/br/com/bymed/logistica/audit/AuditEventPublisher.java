package br.com.bymed.logistica.audit;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Encapsula os dados e o comportamento de `AuditEventPublisher` no domínio da aplicação.
 */
@Component
public class AuditEventPublisher {

    private final ApplicationEventPublisher publisher;

    public AuditEventPublisher(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    public void publicar(String acao, Object detalhes) {
        if (acao == null || acao.isBlank()) {
            throw new IllegalArgumentException("A ação da auditoria é obrigatória.");
        }

        publisher.publishEvent(new AuditEvent(acao.trim(), detalhes));
    }
}
