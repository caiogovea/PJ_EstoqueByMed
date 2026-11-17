package br.com.bymed.logistica.rule;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class MovementRuleService {
    private final MovementRuleRepository repository;

    public MovementRuleService(MovementRuleRepository repository) {
        this.repository = repository;
    }

    public List<MovementRule> listar(boolean somenteAtivas) {
        return somenteAtivas
            ? repository.findByAtivaTrueOrderByVigenteDesdeDesc()
            : repository.findAll();
    }

    public MovementRule buscar(Long id) {
        return repository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Regra não encontrada."));
    }

    public List<MovementRule> buscarPorTipo(String tipo) {
        return repository.findByTipoMovimentacaoIgnoreCaseAndAtivaTrue(tipo);
    }

    @Transactional
    public MovementRule criar(MovementRuleRequest request) {
        MovementRule rule = new MovementRule();
        preencher(rule, request);
        return repository.save(rule);
    }

    @Transactional
    public MovementRule atualizar(Long id, MovementRuleRequest request) {
        MovementRule rule = buscar(id);
        preencher(rule, request);
        return repository.save(rule);
    }

    @Transactional
    public MovementRule ativar(Long id, boolean ativa) {
        MovementRule rule = buscar(id);
        rule.ativa = ativa;
        return repository.save(rule);
    }

    private void preencher(MovementRule rule, MovementRuleRequest request) {
        rule.tipoMovimentacao = request.tipoMovimentacao();
        rule.classe = request.classe();
        rule.configJson = request.configJson();
        rule.ativa = request.ativa() == null || request.ativa();
        rule.descricao = request.descricao();
    }
}
