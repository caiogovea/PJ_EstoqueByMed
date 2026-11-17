
package br.com.bymed.logistica.auth;

import br.com.bymed.logistica.auth.dto.CurrentUserResponse;
import br.com.bymed.logistica.security.AuthenticatedUser;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    @GetMapping("/me")
    public CurrentUserResponse currentUser(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {

        return CurrentUserResponse.from(
            currentUser.getAccount()
        );
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(
            CsrfToken csrfToken
    ) {

        return Map.of(
            "token",
            csrfToken.getToken()
        );
    }
}
