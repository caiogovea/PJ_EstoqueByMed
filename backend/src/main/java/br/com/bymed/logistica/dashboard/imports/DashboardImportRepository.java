package br.com.bymed.logistica.dashboard.imports;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Define as consultas de persistência do domínio de `DashboardImport`.
 */
public interface DashboardImportRepository extends JpaRepository<DashboardImport, UUID> {
    Optional<DashboardImport> findFirstByActiveTrue();
    List<DashboardImport> findTop20ByOrderByCreatedAtDesc();
    boolean existsByFileSha256(String fileSha256);
}
