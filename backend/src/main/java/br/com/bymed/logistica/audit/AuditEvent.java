package br.com.bymed.logistica.audit;

public record AuditEvent(
    String acao,
    Object detalhes
) {}
