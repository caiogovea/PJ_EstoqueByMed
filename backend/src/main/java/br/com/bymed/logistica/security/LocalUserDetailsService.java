package br.com.bymed.logistica.security;

import br.com.bymed.logistica.user.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Implementa as regras de negócio relacionadas a `LocalUserDetails`.
 */
@Service
public class LocalUserDetailsService implements UserDetailsService {

    private final UserRepository repository;

    public LocalUserDetailsService(UserRepository repository) {
        this.repository = repository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        return repository.findByEmailIgnoreCaseAndAtivoTrue(email.trim())
            .map(LocalUserPrincipal::new)
            .orElseThrow(() ->
                new UsernameNotFoundException("Usuário não encontrado ou inativo.")
            );
    }
}
