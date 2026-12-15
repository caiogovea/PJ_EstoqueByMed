package br.com.bymed.logistica.user.dto;

import br.com.bymed.logistica.user.UserAccount;

/**
 * Representa os dados de saída da operação de `User`.
 */
public record UserResponse(
    Long id,
    String nome,
    String iniciais,
    String role,
    String email,
    String fotoUrl,
    Boolean ativo
) {
    public static UserResponse from(UserAccount user) {
        return new UserResponse(
            user.getId(),
            user.getNome(),
            user.getIniciais(),
            user.getRole().getValue(),
            user.getEmail(),
            user.getFotoUrl(),
            user.getAtivo()
        );
    }
}
