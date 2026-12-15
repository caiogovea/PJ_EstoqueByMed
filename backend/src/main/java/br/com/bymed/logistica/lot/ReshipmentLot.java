package br.com.bymed.logistica.lot;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;

/**
 * Encapsula os dados e o comportamento de `ReshipmentLot` no domínio da aplicação.
 */
@Entity
@Table(name = "lotes_reenvio")
public class ReshipmentLot {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, unique = true, length = 120)
    public String barcode;

    @Column(name = "pedido_numero", length = 100, nullable = false)
    public String pedidoNumero;

    @Column(length = 1000, nullable = false)
    public String motivo;

    @Column(name = "destinatario_nome", length = 200)
    public String destinatarioNome;

    @Column(name = "destinatario_endereco", length = 1000)
    public String destinatarioEndereco;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "produtos_json", columnDefinition = "jsonb")
    public JsonNode produtosJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "itens_json", columnDefinition = "jsonb")
    public JsonNode itensJson;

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
