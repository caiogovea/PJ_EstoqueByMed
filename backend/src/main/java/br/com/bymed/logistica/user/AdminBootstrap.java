package br.com.bymed.logistica.user;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Encapsula os dados e o comportamento de `AdminBootstrap` no domínio da aplicação.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap-admin.name:}")
    private String nome;

    @Value("${app.bootstrap-admin.email:}")
    private String email;

    @Value("${app.bootstrap-admin.password:}")
    private String senha;

    public AdminBootstrap(
        UserRepository repository,
        PasswordEncoder passwordEncoder
    ) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        boolean configurado = preenchido(nome)
            && preenchido(email)
            && preenchido(senha);

        boolean parcialmenteConfigurado =
            preenchido(nome) || preenchido(email) || preenchido(senha);

        if (!configurado) {
            if (parcialmenteConfigurado) {
                throw new IllegalStateException(
                    "Configure nome, e-mail e senha do administrador inicial."
                );
            }
            return;
        }

        if (senha.length() < 12) {
            throw new IllegalStateException(
                "A senha do administrador inicial precisa ter pelo menos 12 caracteres."
            );
        }

        String emailNormalizado = email.trim().toLowerCase(Locale.ROOT);

        UserAccount admin = repository
            .findByEmailIgnoreCase(emailNormalizado)
            .orElseGet(UserAccount::new);

        if (admin.getId() != null && admin.getSenhaHash() != null) {
            return;
        }
        admin.setNome(nome.trim());
        admin.setEmail(emailNormalizado);
        admin.setRole(UserRole.ADMINISTRADOR);
        admin.setSenhaHash(passwordEncoder.encode(senha));
        admin.setAtivo(true);

        repository.save(admin);
    }

    private boolean preenchido(String valor) {
        return valor != null && !valor.isBlank();
    }
}
