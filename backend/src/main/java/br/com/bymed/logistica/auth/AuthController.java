package br.com.bymed.logistica.auth;

import br.com.bymed.logistica.audit.AuditActions;
import br.com.bymed.logistica.audit.AuditEventPublisher;
import br.com.bymed.logistica.auth.dto.CurrentUserResponse;
import br.com.bymed.logistica.auth.dto.LoginRequest;
import br.com.bymed.logistica.security.AuthenticatedUser;
import br.com.bymed.logistica.security.LocalUserPrincipal;
import br.com.bymed.logistica.user.UserAccount;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * Expõe os endpoints REST de `Auth` e encaminha as operações para os serviços da aplicação.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final LoginAttemptService loginAttemptService;
    private final AuditEventPublisher auditPublisher;

    public AuthController(
        AuthenticationManager authenticationManager,
        SecurityContextRepository securityContextRepository,
        LoginAttemptService loginAttemptService,
        AuditEventPublisher auditPublisher
    ) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.loginAttemptService = loginAttemptService;
        this.auditPublisher = auditPublisher;
    }

    @PostMapping("/login")
    public CurrentUserResponse login(
        @Valid @RequestBody LoginRequest requestBody,
        HttpServletRequest request,
        HttpServletResponse response
    ) {
        String email = requestBody.email().trim();
        String clientIp = request.getRemoteAddr();
        loginAttemptService.checkAllowed(email, clientIp);

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, requestBody.senha())
            );
        } catch (AuthenticationException exception) {
            loginAttemptService.recordFailure(email, clientIp);
            auditPublisher.publicar(AuditActions.USER_LOGIN_FAILED, Map.of("email", email));
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail ou senha inválidos.");
        }

        loginAttemptService.recordSuccess(email, clientIp);

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        UserAccount account = extractAccount(authentication.getPrincipal());
        auditPublisher.publicar(AuditActions.USER_LOGIN_SUCCESS, Map.of("email", account.getEmail()));
        return CurrentUserResponse.from(account);
    }

    @GetMapping("/me")
    public CurrentUserResponse currentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuário não autenticado.");
        }
        return CurrentUserResponse.from(extractAccount(authentication.getPrincipal()));
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken csrfToken) {
        return Map.of("token", csrfToken.getToken());
    }

    private UserAccount extractAccount(Object principal) {
        if (principal instanceof LocalUserPrincipal localUser) return localUser.getAccount();
        if (principal instanceof AuthenticatedUser oidcUser) return oidcUser.getAccount();
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Tipo de usuário autenticado não reconhecido.");
    }
}
