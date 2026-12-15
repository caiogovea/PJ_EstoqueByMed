package br.com.bymed.logistica.product;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.Size;

/**
 * Representa os dados de entrada recebidos para a operação de `Product`.
 */
public record ProductRequest(
    @Size(max = 200, message = "O nome deve ter no máximo 200 caracteres.")
    String nome,
    @Size(max = 2048, message = "URL da imagem muito longa.")
    String imagemUrl,
    Boolean composto,
    JsonNode componentesJson,
    JsonNode montagemJson,
    @Size(max = 120, message = "O SKU deve ter no máximo 120 caracteres.")
    String skuEcommerce,
    @Size(max = 120, message = "O código de estoque deve ter no máximo 120 caracteres.")
    String codigoEstoque,
    Boolean ativo
) {}
