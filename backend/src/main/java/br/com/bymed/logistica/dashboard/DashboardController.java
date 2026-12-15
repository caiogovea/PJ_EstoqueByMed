package br.com.bymed.logistica.dashboard;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;
import br.com.bymed.logistica.dashboard.imports.DashboardSnapshotAnalyticsService;

/**
 * Expõe os endpoints REST de `Dashboard` e encaminha as operações para os serviços da aplicação.
 */
@RestController
@RequestMapping("/api/v1/dashboard")
@PreAuthorize("hasAnyRole('ADMINISTRADOR', 'ADMINISTRATIVO', 'GESTOR')")
public class DashboardController {
    private final DashboardService service;
    private final DashboardAnalyticsService analyticsService;
    private final DashboardSnapshotAnalyticsService snapshotAnalytics;

    public DashboardController(DashboardService service, DashboardAnalyticsService analyticsService, DashboardSnapshotAnalyticsService snapshotAnalytics) {
        this.service = service;
        this.analyticsService = analyticsService;
        this.snapshotAnalytics = snapshotAnalytics;
    }

    @GetMapping
    public DashboardResponse consultar() {
        return service.consultar();
    }

    @GetMapping("/stock")
    public Map<String, Object> dashboardEstoque(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate
    ) {
        return analyticsService.dashboardEstoque(de, ate);
    }

    @GetMapping("/general")
    public Map<String, Object> dashboardGeral(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
        @RequestParam(required = false) String uf,
        @RequestParam(required = false) String produto
    ) {
        return snapshotAnalytics.dashboard(de, ate, uf, produto);
    }
}
