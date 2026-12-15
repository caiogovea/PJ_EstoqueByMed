package br.com.bymed.logistica.product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;
import java.util.Collection;

/**
 * Define as consultas de persistência do domínio de `Product`.
 */
public interface ProductRepository extends JpaRepository<Product, Long> {
    interface DashboardRow {
        Long getId();
        String getNome();
        String getSkuEcommerce();
        Boolean getAtivo();
    }

    long countByAtivoTrue();
    List<Product> findByAtivoTrue();
    List<Product> findBySkuEcommerceIn(Collection<String> skusEcommerce);
    @Query("select p.id as id, p.nome as nome, p.skuEcommerce as skuEcommerce, p.ativo as ativo from Product p where p.ativo = true")
    List<DashboardRow> findDashboardRowsByAtivoTrue();
    List<Product> findByNomeContainingIgnoreCaseAndAtivoTrue(String nome);
    Optional<Product> findBySkuEcommerce(String skuEcommerce);
    Optional<Product> findByCodigoEstoque(String codigoEstoque);
}
