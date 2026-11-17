package br.com.bymed.logistica.item.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

public record ItemRequest(
    String nome,

    @JsonProperty("categoria_id")
    Long categoriaId,

    String letras,

    @JsonProperty("valor_comercial")
    BigDecimal valorComercial,

    @JsonProperty("imagem_url")
    String imagemUrl,

    @JsonProperty("estoque_minimo")
    BigDecimal estoqueMinimo,

    String especificacao,

    @JsonProperty("custo_montagem")
    BigDecimal custoMontagem,

    @JsonProperty("limite_critico_pct")
    BigDecimal limiteCriticoPct,

    @JsonProperty("limite_bom_pct")
    BigDecimal limiteBomPct,

    Boolean ativo
) {}
