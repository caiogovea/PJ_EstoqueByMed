package br.com.bymed.logistica.user;

import br.com.bymed.logistica.user.dto.CreateUserRequest;
import br.com.bymed.logistica.user.dto.UpdateUserRequest;
import br.com.bymed.logistica.user.dto.UserResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Expõe os endpoints REST de `User` e encaminha as operações para os serviços da aplicação.
 */
@RestController
@RequestMapping("/api/v1/users")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class UserController {

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @GetMapping
    public List<UserResponse> listar() { return service.listar(); }

    @GetMapping("/{id}")
    public UserResponse buscar(@PathVariable Long id) { return service.buscar(id); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse criar(@Valid @RequestBody CreateUserRequest request) { return service.criar(request); }

    @PutMapping("/{id}")
    public UserResponse atualizar(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest request) {
        return service.atualizar(id, request);
    }

    @PatchMapping("/{id}/active")
    public UserResponse alterarAtivo(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        return service.alterarAtivo(id, body != null && Boolean.TRUE.equals(body.get("ativa")));
    }
}
