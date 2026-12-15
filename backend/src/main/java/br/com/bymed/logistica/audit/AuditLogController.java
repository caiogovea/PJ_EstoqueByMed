package br.com.bymed.logistica.audit;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/**
 * Expõe os endpoints REST de `AuditLog` e encaminha as operações para os serviços da aplicação.
 */
@RestController
@RequestMapping("/api/v1/audit-logs")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class AuditLogController {
    private final AuditLogService service;

    public AuditLogController(AuditLogService service) {
        this.service = service;
    }

    @GetMapping
    public List<AuditLog> listar(
        @RequestParam(required = false) String usuario,
        @RequestParam(required = false) String acao
    ) {
        return service.listar(usuario, acao);
    }
}
