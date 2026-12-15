package br.com.bymed.logistica.rule;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDateTime;

/**
 * Encapsula os dados e o comportamento de `RuleHistory` no domínio da aplicação.
 */
@Entity
@Table(name = "historico_regras")
public class RuleHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "regra_id", nullable = false)
    public Long regraId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "config_anterior_json", columnDefinition = "jsonb")
    public JsonNode configAnteriorJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "config_nova_json", columnDefinition = "jsonb")
    public JsonNode configNovaJson;

    @Column(name = "user_id")
    public Long userId;

    @Column(name = "created_at")
    public LocalDateTime createdAt;

    @PrePersist
    protected void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
