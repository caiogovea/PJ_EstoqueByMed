package br.com.bymed.logistica.entry;

import br.com.bymed.logistica.item.Item;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Encapsula os dados e o comportamento de `NFEntry` no domínio da aplicação.
 */
@Entity
@Table(name = "entradas_nf")
public class NFEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "item_id", nullable = false)
    public Item item;

    @Column(name = "codigo_interno", length = 100)
    public String codigoInterno;

    @Column(name = "numero_nf", length = 100)
    public String numeroNf;

    @Column(name = "chave_nf", length = 100)
    public String chaveNf;

    @Column(nullable = false, precision = 15, scale = 3)
    public BigDecimal quantidade;

    @Column(length = 200)
    public String fornecedor;

    @Column(name = "data_recebida")
    public LocalDate dataRecebida;

    @Column(name = "user_id")
    public Long userId;

    @Column(name = "created_at")
    public LocalDateTime createdAt;

    @Column(nullable = false)
    public Boolean estornada = false;

    @PrePersist
    protected void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (estornada == null) estornada = false;
    }
}
