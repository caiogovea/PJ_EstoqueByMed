package br.com.bymed.logistica.occurrence;

import br.com.bymed.logistica.audit.AuditActions;
import br.com.bymed.logistica.audit.AuditEventPublisher;
import br.com.bymed.logistica.security.CurrentUserContext;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Implementa as regras de negócio relacionadas a `Occurrence`.
 */
@Service
public class OccurrenceService {
    private final OccurrenceRepository repository;
    private final CurrentUserContext currentUserContext;
    private final AuditEventPublisher auditPublisher;

    public OccurrenceService(
        OccurrenceRepository repository,
        CurrentUserContext currentUserContext,
        AuditEventPublisher auditPublisher
    ) {
        this.repository = repository;
        this.currentUserContext = currentUserContext;
        this.auditPublisher = auditPublisher;
    }

    @Transactional(readOnly = true)
    public List<Occurrence> listar(String status, String pedidoNumero) {
        if (pedidoNumero != null && !pedidoNumero.isBlank()) return repository.findByPedidoNumeroOrderByCreatedAtDesc(pedidoNumero);
        if (status != null && !status.isBlank()) return repository.findByStatusIgnoreCaseOrderByCreatedAtDesc(status);
        return repository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public Occurrence buscar(Long id) {
        return repository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ocorrência não encontrada."));
    }

    @Transactional
    public Occurrence criar(OccurrenceRequest request) {
        Occurrence occurrence = new Occurrence();
        atualizarDados(occurrence, request);
        occurrence.status = "ABERTA";
        occurrence.userId = currentUserContext.currentUserIdOrNull();
        Occurrence saved = repository.save(occurrence);
        auditPublisher.publicar(AuditActions.OCCURRENCE_CREATED, Map.of("id", saved.id, "pedido", saved.pedidoNumero));
        return saved;
    }

    @Transactional
    public Occurrence atualizar(Long id, OccurrenceRequest request) {
        Occurrence occurrence = buscar(id);
        atualizarDados(occurrence, request);
        Occurrence saved = repository.save(occurrence);
        auditPublisher.publicar(AuditActions.OCCURRENCE_UPDATED, Map.of("id", saved.id));
        return saved;
    }

    @Transactional
    public Occurrence atualizarStatus(Long id, String status) {
        Occurrence occurrence = buscar(id);
        if (status == null || status.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o status.");
        occurrence.status = status.trim().toUpperCase(Locale.ROOT);
        occurrence.concluidaAt = ("CONCLUIDA".equals(occurrence.status) || "RESOLVIDA".equals(occurrence.status))
            ? LocalDateTime.now() : null;
        Occurrence saved = repository.save(occurrence);
        auditPublisher.publicar(AuditActions.OCCURRENCE_STATUS_CHANGED, Map.of("id", saved.id, "status", saved.status));
        return saved;
    }

    private void atualizarDados(Occurrence o, OccurrenceRequest r) {
        o.linkTicket = r.linkTicket();
        o.pedidoNumero = r.pedidoNumero().trim();
        o.produto = r.produto().trim();
        o.tipo = r.tipo().trim();
        o.descricao = r.descricao();
        o.precisaDevolucao = Boolean.TRUE.equals(r.precisaDevolucao());
        o.rastreioDevolucao = r.rastreioDevolucao();
        o.custoDevolucao = r.custoDevolucao();
        o.codigoReenvio = r.codigoReenvio();
        o.custoReenvio = r.custoReenvio();
        o.slaDias = r.slaDias();
    }
}
