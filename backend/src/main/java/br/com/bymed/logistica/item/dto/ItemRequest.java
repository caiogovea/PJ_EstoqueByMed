package br.com.bymed.logistica.item.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Representa os dados de entrada recebidos para a operação de `Item`.
 */
public record ItemRequest(
    @Size(max = 200, message = "O nome deve ter no máximo 200 caracteres.")
    String nome,

    @JsonProperty("categoria_id")
    Long categoriaId,

    @Size(max = 10, message = "Código de letras inválido.")
    String letras,

    @DecimalMin(value = "0.00", message = "O valor comercial não pode ser negativo.")
    @JsonProperty("valor_comercial")
    BigDecimal valorComercial,

    @Size(max = 2048, message = "URL da imagem muito longa.")
    @JsonProperty("imagem_url")
    String imagemUrl,

    @DecimalMin(value = "0.000", message = "O estoque mínimo não pode ser negativo.")
    @JsonProperty("estoque_minimo")
    BigDecimal estoqueMinimo,

    String especificacao,

    @DecimalMin(value = "0.00", message = "O custo de montagem não pode ser negativo.")
    @JsonProperty("custo_montagem")
    BigDecimal custoMontagem,

    @DecimalMin(value = "0.00", message = "O limite crítico não pode ser negativo.")
    @DecimalMax(value = "1000.00", message = "Limite crítico inválido.")
    @JsonProperty("limite_critico_pct")
    BigDecimal limiteCriticoPct,

    @DecimalMin(value = "0.00", message = "O limite bom não pode ser negativo.")
    @DecimalMax(value = "1000.00", message = "Limite bom inválido.")
    @JsonProperty("limite_bom_pct")
    BigDecimal limiteBomPct,

    Boolean ativo
) {}
