package br.com.bymed.logistica.occurrence;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "ocorrencias")
public class Occurrence {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "link_ticket", length = 2048)
    public String linkTicket;

    @Column(name = "pedido_numero", length = 100)
    public String pedidoNumero;

    @Column(length = 200)
    public String produto;

    @Column(length = 100)
    public String tipo;

    @Column(length = 2000)
    public String descricao;

    @Column(name = "precisa_devolucao")
    public Boolean precisaDevolucao = false;

    @Column(name = "rastreio_devolucao", length = 150)
    public String rastreioDevolucao;

    @Column(name = "custo_devolucao", precision = 15, scale = 2)
    public BigDecimal custoDevolucao;

    @Column(name = "codigo_reenvio", length = 150)
    public String codigoReenvio;

    @Column(name = "custo_reenvio", precision = 15, scale = 2)
    public BigDecimal custoReenvio;

    @Column(length = 50)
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
    protected void prePersist() {
        LocalDateTime agora = LocalDateTime.now();
        if (createdAt == null) createdAt = agora;
        if (updatedAt == null) updatedAt = agora;
        if (precisaDevolucao == null) precisaDevolucao = false;
    }

    @PreUpdate
    protected void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
