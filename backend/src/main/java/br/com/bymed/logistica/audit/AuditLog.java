package br.com.bymed.logistica.audit;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDateTime;

@Entity
@Table(name = "audit_log")
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "timestamp", nullable = false)
    public LocalDateTime timestamp;

    @Column(name = "user_id")
    public Long userId;

    @Column(length = 160)
    public String usuario;

    @Column(length = 50)
    public String role;

    @Column(length = 100)
    public String acao;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detalhe", columnDefinition = "jsonb")
    public JsonNode detalhe;

    @PrePersist
    protected void prePersist() {
        if (timestamp == null) timestamp = LocalDateTime.now();
    }
}
