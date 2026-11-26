package br.com.bymed.logistica.user;

import br.com.bymed.logistica.user.dto.CreateUserRequest;
import br.com.bymed.logistica.user.dto.UserResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

@Service
public class UserService {

    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
        UserRepository repository,
        PasswordEncoder passwordEncoder
    ) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listar() {
        return repository.findAllByOrderByNomeAsc()
            .stream()
            .map(UserResponse::from)
            .toList();
    }

    @Transactional
    public UserResponse criar(CreateUserRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        if (repository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Já existe um usuário cadastrado com este e-mail."
            );
        }

        UserRole role;

        try {
            role = UserRole.fromValue(request.role());
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Perfil inválido. Use ADMINISTRADOR, ADMINISTRATIVO, OPERACIONAL ou GESTOR."
            );
        }

        UserAccount user = new UserAccount();
        user.setNome(request.nome().trim());
        user.setIniciais(
            request.iniciais() == null ? null : request.iniciais().trim()
        );
        user.setRole(role);
        user.setEmail(email);
        user.setSenhaHash(passwordEncoder.encode(request.senha()));
        user.setFotoUrl(request.fotoUrl());
        user.setAtivo(true);

        return UserResponse.from(repository.save(user));
    }
}
