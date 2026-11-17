package br.com.bymed.logistica.product.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;

public record ProductRequest(
        @NotBlank(message = "Informe o nome do produto.")
        String nome,
        String imagemUrl,
        Boolean composto,
        JsonNode componentesJson,
        JsonNode montagemJson,
        String skuEcommerce,
        String codigoEstoque
) {}
