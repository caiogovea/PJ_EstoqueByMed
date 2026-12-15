package br.com.bymed.logistica.audit;

/**
 * Transporta os dados de `AuditEvent` como um valor imutável.
 */
public record AuditEvent(
    String acao,
    Object detalhes
) {}
