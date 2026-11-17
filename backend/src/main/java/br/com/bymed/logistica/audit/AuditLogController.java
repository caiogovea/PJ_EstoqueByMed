package br.com.bymed.logistica.audit;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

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
