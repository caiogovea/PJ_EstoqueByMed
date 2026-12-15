
package br.com.bymed.logistica.category;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Define as consultas de persistência do domínio de `Category`.
 */
public interface CategoryRepository
        extends JpaRepository<Category, Long> {

    List<Category> findAllByAtivoTrueOrderByNomeAsc();

    Optional<Category> findByIdAndAtivoTrue(Long id);

    boolean existsByDigitos(String digitos);

    boolean existsByDigitosAndIdNot(
        String digitos,
        Long id
    );
}
