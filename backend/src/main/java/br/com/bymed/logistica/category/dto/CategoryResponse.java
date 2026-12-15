
package br.com.bymed.logistica.category.dto;

import br.com.bymed.logistica.category.Category;

/**
 * Representa os dados de saída da operação de `Category`.
 */
public record CategoryResponse(

    Long id,

    String nome,

    String digitos,

    String cor,

    String created_at,

    String created_by,

    Boolean ativo

) {

    public static CategoryResponse from(Category category) {

        return new CategoryResponse(
            category.getId(),
            category.getNome(),
            category.getDigitos(),
            category.getCor(),
            category.getCreatedAt().toString(),
            category.getCreatedBy(),
            category.getAtivo()
        );
    }
}
