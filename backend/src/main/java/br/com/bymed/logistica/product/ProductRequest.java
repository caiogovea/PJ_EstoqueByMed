package br.com.bymed.logistica.product;

import com.fasterxml.jackson.databind.JsonNode;

public record ProductRequest(
        String nome,
        String imagemUrl,
        Boolean composto,
        JsonNode componentesJson,
        JsonNode montagemJson,
        String skuEcommerce,
        String codigoEstoque,
        Boolean ativo
) {}
