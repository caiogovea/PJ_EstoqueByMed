package br.com.bymed.logistica.user.dto;

import jakarta.validation.constraints.Size;

public record UpdateUserRequest(
    @Size(max = 160) String nome,
    @Size(max = 10) String iniciais,
    String role,
    @Size(min = 12, max = 100) String novaSenha,
    @Size(max = 2048) String fotoUrl,
    Boolean ativo
) {}
