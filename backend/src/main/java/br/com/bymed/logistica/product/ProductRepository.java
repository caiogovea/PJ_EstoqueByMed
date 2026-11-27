package br.com.bymed.logistica.product;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    long countByAtivoTrue();
    List<Product> findByAtivoTrue();
    List<Product> findByNomeContainingIgnoreCaseAndAtivoTrue(String nome);
    Optional<Product> findBySkuEcommerce(String skuEcommerce);
    Optional<Product> findByCodigoEstoque(String codigoEstoque);
}
