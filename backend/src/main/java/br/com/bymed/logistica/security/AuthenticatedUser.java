
package br.com.bymed.logistica.security;

import br.com.bymed.logistica.user.UserAccount;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Encapsula os dados e o comportamento de `AuthenticatedUser` no domínio da aplicação.
 */
public class AuthenticatedUser implements OidcUser {

    private final OidcUser oidcUser;
    private final UserAccount account;
    private final List<GrantedAuthority> authorities;

    public AuthenticatedUser(
            OidcUser oidcUser,
            UserAccount account
    ) {
        this.oidcUser = oidcUser;
        this.account = account;

        List<GrantedAuthority> roles = new ArrayList<>(
            oidcUser.getAuthorities()
        );

        roles.add(
            new SimpleGrantedAuthority(
                "ROLE_" + account.getRole().name()
            )
        );

        this.authorities = List.copyOf(roles);
    }

    public UserAccount getAccount() {
        return account;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public Map<String, Object> getAttributes() {
        return oidcUser.getAttributes();
    }

    @Override
    public Map<String, Object> getClaims() {
        return oidcUser.getClaims();
    }

    @Override
    public String getName() {
        return account.getEmail();
    }

    @Override
    public org.springframework.security.oauth2.core.oidc.OidcIdToken getIdToken() {
        return oidcUser.getIdToken();
    }

    @Override
    public org.springframework.security.oauth2.core.oidc.OidcUserInfo getUserInfo() {
        return oidcUser.getUserInfo();
    }
}
