package br.com.bymed.logistica.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Representa os dados de entrada recebidos para a operação de `CreateUser`.
 */
public record CreateUserRequest(
    @NotBlank @Size(max = 160) String nome,
    @Size(max = 10) String iniciais,
    @NotBlank String role,
    @NotBlank @Email @Size(max = 190) String email,
    @NotBlank @Size(min = 12, max = 100) String senha,
    @Size(max = 2048) String fotoUrl
) {}
