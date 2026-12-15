package br.com.bymed.logistica.product;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;

/**
 * Encapsula os dados e o comportamento de `Product` no domínio da aplicação.
 */
@Entity
@Table(name = "produtos")
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, length = 200)
    public String nome;

    @Column(name = "imagem_url", length = 2048)
    public String imagemUrl;

    @Column(nullable = false)
    public Boolean composto = false;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "componentes_json", columnDefinition = "jsonb")
    public JsonNode componentesJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "montagem_json", columnDefinition = "jsonb")
    public JsonNode montagemJson;

    @Column(name = "sku_ecommerce", length = 120)
    public String skuEcommerce;

    @Column(name = "codigo_estoque", length = 120)
    public String codigoEstoque;

    @Column(nullable = false)
    public Boolean ativo = true;

    @Column(name = "created_at")
    public LocalDateTime createdAt;

    @Column(name = "created_by", length = 100)
    public String createdBy;

    @PrePersist
    protected void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (ativo == null) ativo = true;
        if (composto == null) composto = false;
    }
}
