package br.com.bymed.logistica.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Representa os dados de entrada recebidos para a operação de `Login`.
 */
public record LoginRequest(
    @NotBlank @Email String email,
    @NotBlank String senha
) {}
