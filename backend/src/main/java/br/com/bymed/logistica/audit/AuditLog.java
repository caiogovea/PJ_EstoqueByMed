package br.com.bymed.logistica.audit;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;

/**
 * Encapsula os dados e o comportamento de `AuditLog` no domínio da aplicação.
 */
@Entity
@Table(name = "audit_log")
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "timestamp")
    public LocalDateTime timestamp;

    @Column(name = "user_id")
    public Long userId;

    public String usuario;
    public String role;
    public String acao;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detalhe", columnDefinition = "jsonb")
    public JsonNode detalhe;

    @PrePersist
    public void prePersist() {
        if (timestamp == null) timestamp = LocalDateTime.now();
    }
}
