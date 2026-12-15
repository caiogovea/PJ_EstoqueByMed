
package br.com.bymed.logistica.category;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Encapsula os dados e o comportamento de `Category` no domínio da aplicação.
 */
@Entity
@Table(
    name = "categorias",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_categorias_digitos",
            columnNames = "digitos"
        )
    }
)
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 160)
    private String nome;

    @Column(nullable = false, length = 2)
    private String digitos;

    @Column(nullable = false, length = 20)
    private String cor = "#e8ea19";

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(nullable = false)
    private Boolean ativo = true;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    protected Category() {
    }

    public static Category novaCategoria(
        String nome,
        String digitos,
        String createdBy
    ) {
        Category categoria = new Category();
        categoria.update(nome, digitos, "#e8ea19");
        categoria.setCreatedBy(createdBy);
        return categoria;
    }

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }

        if (cor == null || cor.isBlank()) {
            cor = "#e8ea19";
        }

        if (ativo == null) {
            ativo = true;
        }
    }

    public void update(
            String nome,
            String digitos,
            String cor
    ) {
        this.nome = nome;
        this.digitos = digitos;
        this.cor = cor;
    }

    public void deactivate() {
        this.ativo = false;
        this.deletedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getDigitos() {
        return digitos;
    }

    public String getCor() {
        return cor;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public Boolean getAtivo() {
        return ativo;
    }

    public LocalDateTime getDeletedAt() {
        return deletedAt;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }
}
