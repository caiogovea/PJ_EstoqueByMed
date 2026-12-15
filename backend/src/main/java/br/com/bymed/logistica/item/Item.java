
package br.com.bymed.logistica.item;

import br.com.bymed.logistica.category.Category;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Encapsula os dados e o comportamento de `Item` no domínio da aplicação.
 */
@Entity
@Table(name = "itens")
public class Item {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id", nullable = false)
    public Category categoria;

    @Column(length = 200)
    public String nome;

    @Column(name = "codigo_interno", length = 100)
    public String codigoInterno;

    @Column(name = "valor_comercial", precision = 15, scale = 2)
    public BigDecimal valorComercial;

    @Column(name = "imagem_url", length = 2048)
    public String imagemUrl;

    @Column(name = "estoque_minimo", precision = 15, scale = 3)
    public BigDecimal estoqueMinimo = BigDecimal.ZERO;

    @Column(name = "entradas", precision = 15, scale = 3)
    public BigDecimal entradas = BigDecimal.ZERO;

    @Column(name = "saidas", precision = 15, scale = 3)
    public BigDecimal saidas = BigDecimal.ZERO;

    @Column(name = "qtd_estoque", precision = 15, scale = 3)
    public BigDecimal quantidadeEstoque = BigDecimal.ZERO;

    @Column(name = "qtd_defeito", precision = 15, scale = 3)
    public BigDecimal quantidadeDefeito = BigDecimal.ZERO;

    @Column(name = "qtd_reservada", precision = 15, scale = 3)
    public BigDecimal quantidadeReservada = BigDecimal.ZERO;

    @Column(length = 500)
    public String especificacao;

    @Column(name = "custo_montagem", precision = 15, scale = 2)
    public BigDecimal custoMontagem;

    @Column(name = "ultima_movimentacao")
    public LocalDateTime ultimaMovimentacao;

    @Column(nullable = false)
    public Boolean ativo = true;

    @Column(name = "created_at", nullable = false)
    public LocalDateTime createdAt;

    @Column(name = "created_by", length = 100)
    public String createdBy;

    @Column(name = "limite_critico_pct", precision = 8, scale = 2)
    public BigDecimal limiteCriticoPct = new BigDecimal("30");

    @Column(name = "limite_bom_pct", precision = 8, scale = 2)
    public BigDecimal limiteBomPct = new BigDecimal("70");

    @PrePersist
    protected void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public BigDecimal getEstoqueDisponivel() {
        return quantidadeEstoque.subtract(quantidadeReservada);
    }
}
