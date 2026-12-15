package br.com.bymed.logistica.rule;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Expõe os endpoints REST de `MovementRule` e encaminha as operações para os serviços da aplicação.
 */
@RestController
@RequestMapping("/api/v1/rules")
public class MovementRuleController {
    private final MovementRuleService service;

    public MovementRuleController(MovementRuleService service) {
        this.service = service;
    }

    @GetMapping
    public List<MovementRule> listar(@RequestParam(defaultValue = "false") boolean somenteAtivas) {
        return service.listar(somenteAtivas);
    }

    @GetMapping("/{id}")
    public MovementRule buscar(@PathVariable Long id) {
        return service.buscar(id);
    }

    @GetMapping("/type/{tipo}")
    public List<MovementRule> buscarPorTipo(@PathVariable String tipo) {
        return service.buscarPorTipo(tipo);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public MovementRule criar(@Valid @RequestBody MovementRuleRequest request) {
        return service.criar(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public MovementRule atualizar(@PathVariable Long id, @Valid @RequestBody MovementRuleRequest request) {
        return service.atualizar(id, request);
    }

    @PatchMapping("/{id}/active")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO')")
    public MovementRule ativar(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        return service.ativar(id, body != null && Boolean.TRUE.equals(body.get("ativa")));
    }
}
