package br.com.bymed.logistica.audit;

import br.com.bymed.logistica.security.AuthenticatedUser;
import br.com.bymed.logistica.security.LocalUserPrincipal;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Encapsula os dados e o comportamento de `AuditLogger` no domínio da aplicação.
 */
@Service
public class AuditLogger {

    private final AuditLogRepository repository;
    private final ObjectMapper objectMapper;

    public AuditLogger(AuditLogRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AuditLog registrar(String acao, Object detalhes) {
        if (acao == null || acao.isBlank()) {
            throw new IllegalArgumentException("A ação da auditoria é obrigatória.");
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        AuditLog log = new AuditLog();
        log.acao = acao.trim();

        if (authentication != null
            && authentication.isAuthenticated()
            && !"anonymousUser".equals(authentication.getPrincipal())) {
            Object principal = authentication.getPrincipal();
            if (principal instanceof LocalUserPrincipal localUser && localUser.getAccount() != null) {
                log.userId = localUser.getAccount().getId();
            } else if (principal instanceof AuthenticatedUser oidcUser && oidcUser.getAccount() != null) {
                log.userId = oidcUser.getAccount().getId();
            }
            log.usuario = authentication.getName();
            log.role = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .findFirst()
                .orElse(null);
        } else {
            log.usuario = "sistema";
            log.role = "SISTEMA";
        }

        if (detalhes != null) {
            log.detalhe = objectMapper.valueToTree(detalhes);
        }
        return repository.save(log);
    }
}
