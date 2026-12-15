
package br.com.bymed.logistica.security;

import br.com.bymed.logistica.user.UserAccount;
import br.com.bymed.logistica.user.UserRepository;

import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import org.springframework.stereotype.Service;

/**
 * Implementa as regras de negócio relacionadas a `WorkspaceOidcUser`.
 */
@Service
public class WorkspaceOidcUserService extends OidcUserService {

    private final UserRepository userRepository;

    public WorkspaceOidcUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest request)
            throws OAuth2AuthenticationException {

        OidcUser googleUser = super.loadUser(request);

        String email = googleUser.getClaimAsString("email");

        if (email == null || email.isBlank()) {
            throw denied(
                "O Google não forneceu um e-mail válido."
            );
        }

        Boolean verified = googleUser.getAttribute("email_verified");

        if (!Boolean.TRUE.equals(verified)) {
            throw denied(
                "O e-mail da conta Google não foi verificado."
            );
        }

        UserAccount account = userRepository
            .findByEmailIgnoreCaseAndAtivoTrue(email.trim())
            .orElseThrow(() -> denied(
                "Conta não cadastrada ou desativada. Solicite acesso ao Administrador."
            ));

        if (account.getRole() == null) {
            throw denied(
                "O usuário não possui um perfil válido."
            );
        }

        return new AuthenticatedUser(
            googleUser,
            account
        );
    }

    private OAuth2AuthenticationException denied(String message) {

        OAuth2Error error = new OAuth2Error(
            "access_denied",
            message,
            null
        );

        return new OAuth2AuthenticationException(error);
    }
}
