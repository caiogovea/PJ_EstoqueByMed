
package br.com.bymed.logistica.user;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

@Entity
@Table(name = "usuarios", uniqueConstraints = {
        @UniqueConstraint(name = "uk_usuarios_email", columnNames = "email")
})
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nome", nullable = false, length = 160)
    private String nome;

    @Column(name = "iniciais", length = 10)
    private String iniciais;

    @Convert(converter = UserRoleConverter.class)
    @Column(name = "role", nullable = false, length = 30)
    private UserRole role;

    @Column(name = "email", nullable = false, length = 190)
    private String email;

    @JsonIgnore
    @Column(name = "senha_hash", length = 255)
    private String senhaHash;

    @Column(name = "foto_url", length = 2048)
    private String fotoUrl;

    @Column(name = "ativo", nullable = false)
    private Boolean ativo = true;

    protected UserAccount() {
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getIniciais() {
        return iniciais;
    }

    public UserRole getRole() {
        return role;
    }

    public String getEmail() {
        return email;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public String getFotoUrl() {
        return fotoUrl;
    }

    public Boolean getAtivo() {
        return ativo;
    }

    public boolean isAtivo() {
        return Boolean.TRUE.equals(ativo);
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public void setIniciais(String iniciais) {
        this.iniciais = iniciais;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public void setSenhaHash(String senhaHash) {
        this.senhaHash = senhaHash;
    }

    public void setFotoUrl(String fotoUrl) {
        this.fotoUrl = fotoUrl;
    }

    public void setAtivo(Boolean ativo) {
        this.ativo = ativo;
    }
}
