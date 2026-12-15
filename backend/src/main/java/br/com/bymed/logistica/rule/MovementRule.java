package br.com.bymed.logistica.rule;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;

/**
 * Encapsula os dados e o comportamento de `MovementRule` no domínio da aplicação.
 */
@Entity
@Table(name = "regras")
public class MovementRule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "tipo_movimentacao")
    public String tipoMovimentacao;

    public String classe;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "config_json", columnDefinition = "jsonb")
    public JsonNode configJson;

    public Boolean ativa = true;

    @Column(name = "vigente_desde")
    public LocalDateTime vigenteDesde;

    public String descricao;

    @PrePersist
    public void prePersist() {
        if (ativa == null) ativa = true;
        if (vigenteDesde == null) vigenteDesde = LocalDateTime.now();
    }
}
