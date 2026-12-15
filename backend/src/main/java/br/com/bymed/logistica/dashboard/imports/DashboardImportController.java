package br.com.bymed.logistica.dashboard.imports;

import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;

/**
 * Expõe os endpoints REST de `DashboardImport` e encaminha as operações para os serviços da aplicação.
 */
@RestController
@RequestMapping("/api/v1/dashboard-imports")
@PreAuthorize("hasAnyRole('ADMINISTRADOR','ADMINISTRATIVO')")
public class DashboardImportController {
    private final DashboardImportService service;
    public DashboardImportController(DashboardImportService service) { this.service=service; }
    @PostMapping(value="/preview", consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String,Object> preview(@RequestPart("file") MultipartFile file) { return service.preview(file); }
    @PostMapping("/{id}/activate") public Map<String,Object> activate(@PathVariable UUID id) { return service.activate(id); }
    @GetMapping("/active") @PreAuthorize("hasAnyRole('ADMINISTRADOR','ADMINISTRATIVO','GESTOR')") public Map<String,Object> active() { return service.active(); }
    @GetMapping("/history") @PreAuthorize("hasAnyRole('ADMINISTRADOR','ADMINISTRATIVO','GESTOR')") public List<Map<String,Object>> history() { return service.history(); }
}
