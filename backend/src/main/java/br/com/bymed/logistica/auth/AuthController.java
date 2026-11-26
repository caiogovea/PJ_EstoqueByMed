package br.com.bymed.logistica.auth;

import br.com.bymed.logistica.auth.dto.CurrentUserResponse;
import br.com.bymed.logistica.auth.dto.LoginRequest;
import br.com.bymed.logistica.security.AuthenticatedUser;
import br.com.bymed.logistica.security.LocalUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;

    public AuthController(
        AuthenticationManager authenticationManager,
        SecurityContextRepository securityContextRepository
    ) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
    }

    @PostMapping("/login")
    public CurrentUserResponse login(
        @Valid @RequestBody LoginRequest requestBody,
        HttpServletRequest request,
        HttpServletResponse response
    ) {
        Authentication authentication;

        try {
            authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                    requestBody.email().trim(),
                    requestBody.senha()
                )
            );
        } catch (AuthenticationException exception) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "E-mail ou senha inválidos."
            );
        }

        SecurityContext context =
            SecurityContextHolder.createEmptyContext();

        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        securityContextRepository.saveContext(
            context,
            request,
            response
        );

        LocalUserPrincipal principal =
            (LocalUserPrincipal) authentication.getPrincipal();

        return CurrentUserResponse.from(principal.getAccount());
    }

    @GetMapping("/me")
    public CurrentUserResponse currentUser(
        Authentication authentication
    ) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Usuário não autenticado."
            );
        }

        Object principal = authentication.getPrincipal();

        if (principal instanceof LocalUserPrincipal localUser) {
            return CurrentUserResponse.from(localUser.getAccount());
        }

        if (principal instanceof AuthenticatedUser oidcUser) {
            return CurrentUserResponse.from(oidcUser.getAccount());
        }

        throw new ResponseStatusException(
            HttpStatus.UNAUTHORIZED,
            "Tipo de usuário autenticado não reconhecido."
        );
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken csrfToken) {
        return Map.of("token", csrfToken.getToken());
    }
}
