package br.com.bymed.logistica.lot;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;

/**
 * Encapsula os dados e o comportamento de `TransferLot` no domínio da aplicação.
 */
@Entity
@Table(name = "lotes_transferencia")
public class TransferLot {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, unique = true, length = 120)
    public String barcode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "itens_json", columnDefinition = "jsonb")
    public JsonNode itensJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "produtos_json", columnDefinition = "jsonb")
    public JsonNode produtosJson;

    @Column(name = "setor_destino", length = 160, nullable = false)
    public String setorDestino;

    @Column(length = 160, nullable = false)
    public String solicitante;

    @Column(length = 1000)
    public String observacao;

    @Column(length = 40, nullable = false)
    public String status;

    @Column(name = "created_at")
    public LocalDateTime createdAt;

    @Column(name = "created_by")
    public Long createdBy;

    @Column(name = "bipado_at")
    public LocalDateTime bipadoAt;

    @Column(name = "bipado_por")
    public Long bipadoPor;

    @PrePersist
    protected void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
