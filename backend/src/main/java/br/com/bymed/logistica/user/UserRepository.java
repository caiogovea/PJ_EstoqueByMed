
package br.com.bymed.logistica.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository
        extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByEmailIgnoreCase(String email);

    Optional<UserAccount> findByEmailIgnoreCaseAndAtivoTrue(
        String email
    );

    boolean existsByEmailIgnoreCase(String email);

    List<UserAccount> findAllByOrderByNomeAsc();
}
