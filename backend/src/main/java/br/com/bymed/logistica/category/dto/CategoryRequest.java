
package br.com.bymed.logistica.category.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Representa os dados de entrada recebidos para a operação de `Category`.
 */
public record CategoryRequest(

    @NotBlank(message = "Informe o nome da categoria.")
    @Size(max = 160, message = "O nome deve ter no máximo 160 caracteres.")
    String nome,

    @NotBlank(message = "Informe os caracteres identificadores.")
    String digitos,

    @Size(max = 20, message = "A cor deve ter no máximo 20 caracteres.")
    String cor

) {
}
