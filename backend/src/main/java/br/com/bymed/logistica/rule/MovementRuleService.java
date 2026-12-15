package br.com.bymed.logistica.rule;

import br.com.bymed.logistica.audit.AuditActions;
import br.com.bymed.logistica.audit.AuditEventPublisher;
import br.com.bymed.logistica.security.CurrentUserContext;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/**
 * Implementa as regras de negócio relacionadas a `MovementRule`.
 */
@Service
public class MovementRuleService {
    private final MovementRuleRepository repository;
    private final RuleHistoryRepository historyRepository;
    private final CurrentUserContext currentUserContext;
    private final AuditEventPublisher auditPublisher;

    public MovementRuleService(
        MovementRuleRepository repository,
        RuleHistoryRepository historyRepository,
        CurrentUserContext currentUserContext,
        AuditEventPublisher auditPublisher
    ) {
        this.repository = repository;
        this.historyRepository = historyRepository;
        this.currentUserContext = currentUserContext;
        this.auditPublisher = auditPublisher;
    }

    @Transactional(readOnly = true)
    public List<MovementRule> listar(boolean somenteAtivas) {
        return somenteAtivas
            ? repository.findByAtivaTrueOrderByVigenteDesdeDesc()
            : repository.findAll();
    }

    @Transactional(readOnly = true)
    public MovementRule buscar(Long id) {
        return repository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Regra não encontrada."));
    }

    @Transactional(readOnly = true)
    public List<MovementRule> buscarPorTipo(String tipo) {
        return repository.findByTipoMovimentacaoIgnoreCaseAndAtivaTrue(tipo);
    }

    @Transactional
    public MovementRule criar(MovementRuleRequest request) {
        MovementRule rule = new MovementRule();
        preencher(rule, request);
        MovementRule saved = repository.save(rule);
        auditPublisher.publicar(AuditActions.RULE_CREATED, Map.of("ruleId", saved.id));
        return saved;
    }

    @Transactional
    public MovementRule atualizar(Long id, MovementRuleRequest request) {
        MovementRule rule = buscar(id);

        RuleHistory history = new RuleHistory();
        history.regraId = rule.id;
        history.configAnteriorJson = rule.configJson != null ? rule.configJson.deepCopy() : null;
        history.configNovaJson = request.configJson();
        history.userId = currentUserContext.currentUserIdOrNull();
        historyRepository.save(history);

        preencher(rule, request);
        MovementRule saved = repository.save(rule);
        auditPublisher.publicar(AuditActions.RULE_UPDATED, Map.of("ruleId", saved.id));
        return saved;
    }

    @Transactional
    public MovementRule ativar(Long id, boolean ativa) {
        MovementRule rule = buscar(id);
        rule.ativa = ativa;
        MovementRule saved = repository.save(rule);
        auditPublisher.publicar(
            ativa ? AuditActions.RULE_ACTIVATED : AuditActions.RULE_DEACTIVATED,
            Map.of("ruleId", saved.id, "ativa", ativa)
        );
        return saved;
    }

    private void preencher(MovementRule rule, MovementRuleRequest request) {
        rule.tipoMovimentacao = request.tipoMovimentacao();
        rule.classe = request.classe();
        rule.configJson = request.configJson();
        rule.ativa = request.ativa() == null || request.ativa();
        rule.descricao = request.descricao();
    }
}
