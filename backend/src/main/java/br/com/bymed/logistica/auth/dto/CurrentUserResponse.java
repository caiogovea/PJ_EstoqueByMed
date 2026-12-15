
package br.com.bymed.logistica.auth.dto;

import br.com.bymed.logistica.user.UserAccount;

/**
 * Representa os dados de saída da operação de `CurrentUser`.
 */
public record CurrentUserResponse(

    Long id,

    String nome,

    String iniciais,

    String role,

    String email,

    String foto_url,

    Boolean ativo

) {

    public static CurrentUserResponse from(
            UserAccount user
    ) {

        return new CurrentUserResponse(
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
