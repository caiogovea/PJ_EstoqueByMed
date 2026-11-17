package br.com.bymed.logistica.product;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findByAtivoTrue();
    Optional<Product> findBySkuEcommerce(String skuEcommerce);
    Optional<Product> findByCodigoEstoque(String codigoEstoque);
    boolean existsBySkuEcommerce(String skuEcommerce);
}
