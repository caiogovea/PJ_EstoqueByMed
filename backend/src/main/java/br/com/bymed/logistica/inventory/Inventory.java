package br.com.bymed.logistica.inventory;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;

/**
 * Encapsula os dados e o comportamento de `Inventory` no domínio da aplicação.
 */
@Entity
@Table(name = "inventarios")
public class Inventory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "contagens_json", columnDefinition = "jsonb")
    public JsonNode contagensJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "ajustes_json", columnDefinition = "jsonb")
    public JsonNode ajustesJson;

    @Column(name = "user_id")
    public Long userId;

    @Column(name = "usuario_nome")
    public String usuarioNome;

    @Column(name = "created_at")
    public LocalDateTime createdAt;

    public String status = "PENDENTE";

    @Column(name = "aprovado_por")
    public Long aprovadoPor;

    @Column(name = "aprovado_por_nome")
    public String aprovadoPorNome;

    @Column(name = "aprovado_at")
    public LocalDateTime aprovadoAt;

    @Column(name = "rejeitado_motivo")
    public String rejeitadoMotivo;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (status == null) status = "PENDENTE";
    }
}
