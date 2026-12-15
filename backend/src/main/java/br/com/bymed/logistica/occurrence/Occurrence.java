package br.com.bymed.logistica.occurrence;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Encapsula os dados e o comportamento de `Occurrence` no domínio da aplicação.
 */
@Entity
@Table(name = "ocorrencias")
public class Occurrence {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "link_ticket")
    public String linkTicket;

    @Column(name = "pedido_numero")
    public String pedidoNumero;

    public String produto;
    public String tipo;
    public String descricao;

    @Column(name = "precisa_devolucao")
    public Boolean precisaDevolucao = false;

    @Column(name = "rastreio_devolucao")
    public String rastreioDevolucao;

    @Column(name = "custo_devolucao")
    public BigDecimal custoDevolucao;

    @Column(name = "codigo_reenvio")
    public String codigoReenvio;

    @Column(name = "custo_reenvio")
    public BigDecimal custoReenvio;

    public String status;

    @Column(name = "sla_dias")
    public Integer slaDias;

    @Column(name = "user_id")
    public Long userId;

    @Column(name = "created_at")
    public LocalDateTime createdAt;

    @Column(name = "updated_at")
    public LocalDateTime updatedAt;

    @Column(name = "concluida_at")
    public LocalDateTime concluidaAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = createdAt;
        if (status == null) status = "ABERTA";
        if (precisaDevolucao == null) precisaDevolucao = false;
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
