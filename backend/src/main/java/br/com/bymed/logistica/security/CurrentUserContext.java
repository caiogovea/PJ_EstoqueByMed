package br.com.bymed.logistica.security;

import br.com.bymed.logistica.user.UserAccount;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

/**
 * Encapsula os dados e o comportamento de `CurrentUserContext` no domínio da aplicação.
 */
@Component
public class CurrentUserContext {

    public Optional<Identity> current() {
        Authentication authentication =
            SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
            || !authentication.isAuthenticated()
            || authentication.getPrincipal() == null
            || "anonymousUser".equals(authentication.getPrincipal())) {
            return Optional.empty();
        }

        List<String> roles = authentication.getAuthorities()
            .stream()
            .map(GrantedAuthority::getAuthority)
            .toList();

        UserAccount account = extractAccount(authentication.getPrincipal());

        return Optional.of(new Identity(
            account != null ? account.getId() : null,
            account != null ? account.getNome() : authentication.getName(),
            authentication.getName(),
            roles,
            account
        ));
    }

    private UserAccount extractAccount(Object principal) {
        if (principal instanceof LocalUserPrincipal localUser) {
            return localUser.getAccount();
        }
        if (principal instanceof AuthenticatedUser oidcUser) {
            return oidcUser.getAccount();
        }
        return null;
    }

    public Identity requireAuthenticated() {
        return current().orElseThrow(() ->
            new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Usuário não autenticado."
            )
        );
    }

    public UserAccount requireAccount() {
        UserAccount account = requireAuthenticated().account();
        if (account == null) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Conta de usuário autenticada não identificada."
            );
        }
        return account;
    }

    public Long currentUserIdOrNull() {
        return current().map(Identity::userId).orElse(null);
    }

    public String requireUsername() {
        return requireAuthenticated().username();
    }

    public boolean hasRole(String role) {
        return current()
            .map(identity -> identity.roles().contains(role)
                || identity.roles().contains("ROLE_" + role))
            .orElse(false);
    }

    /**
     * Transporta os dados de `Identity` como um valor imutável.
     */
    public record Identity(
        Long userId,
        String nome,
        String username,
        List<String> roles,
        UserAccount account
    ) {}
}
