package br.com.bymed.logistica.dashboard.imports;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Encapsula os dados e o comportamento de `DashboardImport` no domínio da aplicação.
 */
@Entity
@Table(name = "dashboard_imports")
public class DashboardImport {
    @Id public UUID id;
    @Column(nullable = false, length = 24) public String status;
    @Column(name = "file_name", nullable = false, length = 255) public String fileName;
    @Column(name = "file_sha256", nullable = false, length = 64) public String fileSha256;
    @Column(name = "imported_by", length = 160) public String importedBy;
    @Column(name = "created_at", nullable = false) public LocalDateTime createdAt;
    @Column(name = "activated_at") public LocalDateTime activatedAt;
    @Column(name = "data_cutoff_at") public LocalDateTime dataCutoffAt;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "row_counts", columnDefinition = "jsonb", nullable = false) public JsonNode rowCounts;
    @JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition = "jsonb", nullable = false) public JsonNode report;
    @JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition = "jsonb") public JsonNode payload;
    @Column(name = "duplicate_content", nullable = false) public boolean duplicateContent;
    @Column(nullable = false) public boolean active;
}
