package br.com.bymed.logistica.movement;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;

/**
 * Encapsula os dados e o comportamento de `Movement` no domínio da aplicação.
 */
@Entity
@Table(name = "movimentacoes")
public class Movement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(length = 40, nullable = false)
    public String tipo;

    @Column(length = 80, nullable = false)
    public String classe;

    @Column(length = 80)
    public String origem;

    @Column(length = 120)
    public String barcode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "pedidos_json", columnDefinition = "jsonb")
    public JsonNode pedidosJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "itens_json", columnDefinition = "jsonb")
    public JsonNode itensJson;

    @Column(name = "setor_destino", length = 160)
    public String setorDestino;

    @Column(length = 160)
    public String solicitante;

    @Column(length = 1000)
    public String motivo;

    @Column(name = "pedido_numero", length = 100)
    public String pedidoNumero;

    @Column(name = "referencia_id")
    public Long referenciaId;

    @Column(nullable = false)
    public Boolean estornada = false;

    @Column(name = "movimentacao_origem_id")
    public Long movimentacaoOrigemId;

    @Column(name = "user_id")
    public Long userId;

    @Column(name = "created_at")
    public LocalDateTime createdAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detalhes", columnDefinition = "jsonb")
    public JsonNode detalhes;

    @PrePersist
    protected void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (estornada == null) estornada = false;
    }
}
