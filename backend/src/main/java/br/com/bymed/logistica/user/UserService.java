package br.com.bymed.logistica.user;

import br.com.bymed.logistica.audit.AuditActions;
import br.com.bymed.logistica.audit.AuditEventPublisher;
import br.com.bymed.logistica.security.CurrentUserContext;
import br.com.bymed.logistica.user.dto.CreateUserRequest;
import br.com.bymed.logistica.user.dto.UpdateUserRequest;
import br.com.bymed.logistica.user.dto.UserResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Implementa as regras de negócio relacionadas a `User`.
 */
@Service
public class UserService {

    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUserContext currentUserContext;
    private final AuditEventPublisher auditPublisher;

    public UserService(
        UserRepository repository,
        PasswordEncoder passwordEncoder,
        CurrentUserContext currentUserContext,
        AuditEventPublisher auditPublisher
    ) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.currentUserContext = currentUserContext;
        this.auditPublisher = auditPublisher;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listar() {
        return repository.findAllByOrderByNomeAsc().stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse buscar(Long id) {
        return UserResponse.from(obterEntidade(id));
    }

    @Transactional
    public UserResponse criar(CreateUserRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (repository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe um usuário cadastrado com este e-mail.");
        }
        UserRole role = parseRole(request.role());
        UserAccount user = new UserAccount();
        user.setNome(request.nome().trim());
        user.setIniciais(request.iniciais() == null ? null : request.iniciais().trim());
        user.setRole(role);
        user.setEmail(email);
        user.setSenhaHash(passwordEncoder.encode(request.senha()));
        user.setFotoUrl(request.fotoUrl());
        user.setAtivo(true);

        UserAccount saved = repository.save(user);
        auditPublisher.publicar(AuditActions.USER_CREATED, Map.of("userId", saved.getId(), "email", saved.getEmail()));
        return UserResponse.from(saved);
    }

    @Transactional
    public UserResponse atualizar(Long id, UpdateUserRequest request) {
        UserAccount user = obterEntidade(id);
        if (request.nome() != null && !request.nome().isBlank()) user.setNome(request.nome().trim());
        if (request.iniciais() != null) user.setIniciais(request.iniciais().trim());
        if (request.role() != null && !request.role().isBlank()) user.setRole(parseRole(request.role()));
        if (request.fotoUrl() != null) user.setFotoUrl(request.fotoUrl().trim());
        if (request.novaSenha() != null && !request.novaSenha().isBlank()) {
            user.setSenhaHash(passwordEncoder.encode(request.novaSenha()));
        }
        if (request.ativo() != null) {
            validarAutoDesativacao(id, request.ativo());
            user.setAtivo(request.ativo());
        }
        UserAccount saved = repository.save(user);
        auditPublisher.publicar(AuditActions.USER_UPDATED, Map.of("userId", saved.getId(), "ativo", saved.getAtivo()));
        return UserResponse.from(saved);
    }

    @Transactional
    public UserResponse alterarAtivo(Long id, boolean ativo) {
        validarAutoDesativacao(id, ativo);
        UserAccount user = obterEntidade(id);
        user.setAtivo(ativo);
        UserAccount saved = repository.save(user);
        auditPublisher.publicar(AuditActions.USER_UPDATED, Map.of("userId", saved.getId(), "ativo", ativo));
        return UserResponse.from(saved);
    }

    private void validarAutoDesativacao(Long targetId, boolean ativo) {
        Long currentId = currentUserContext.currentUserIdOrNull();
        if (!ativo && currentId != null && Objects.equals(currentId, targetId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Você não pode desativar a sua própria conta.");
        }
    }

    private UserRole parseRole(String rawRole) {
        try {
            return UserRole.fromValue(rawRole);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Perfil inválido. Use ADMINISTRADOR, ADMINISTRATIVO, OPERACIONAL ou GESTOR."
            );
        }
    }

    private UserAccount obterEntidade(Long id) {
        return repository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado."));
    }
}
