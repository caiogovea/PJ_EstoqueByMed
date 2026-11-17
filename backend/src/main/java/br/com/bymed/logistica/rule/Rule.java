package br.com.bymed.logistica.rule;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDateTime;

@Entity
@Table(name = "regras")
public class Rule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "tipo_movimentacao", length = 100)
    public String tipoMovimentacao;

    @Column(length = 100)
    public String classe;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "config_json", columnDefinition = "jsonb")
    public JsonNode configJson;

    @Column(nullable = false)
    public Boolean ativa = true;

    @Column(name = "vigente_desde")
    public LocalDateTime vigenteDesde;

    @Column(length = 1000)
    public String descricao;

    @PrePersist
    protected void prePersist() {
        if (vigenteDesde == null) vigenteDesde = LocalDateTime.now();
        if (ativa == null) ativa = true;
    }
}
