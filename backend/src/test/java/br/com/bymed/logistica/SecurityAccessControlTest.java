package br.com.bymed.logistica;

import br.com.bymed.logistica.category.CategoryController;
import br.com.bymed.logistica.category.CategoryService;
import br.com.bymed.logistica.category.dto.CategoryResponse;
import br.com.bymed.logistica.common.exception.GlobalExceptionHandler;
import br.com.bymed.logistica.config.CorsConfig;
import br.com.bymed.logistica.config.SecurityConfig;
import br.com.bymed.logistica.item.ItemController;
import br.com.bymed.logistica.dashboard.DashboardAnalyticsService;
import br.com.bymed.logistica.dashboard.DashboardController;
import br.com.bymed.logistica.dashboard.DashboardService;
import br.com.bymed.logistica.dashboard.imports.DashboardImportController;
import br.com.bymed.logistica.dashboard.imports.DashboardImportService;
import br.com.bymed.logistica.dashboard.imports.DashboardSnapshotAnalyticsService;
import br.com.bymed.logistica.item.ItemService;
import br.com.bymed.logistica.item.ItemImportService;
import br.com.bymed.logistica.sale.SaleLotController;
import br.com.bymed.logistica.sale.SaleLotService;
import br.com.bymed.logistica.security.CurrentUserContext;
import br.com.bymed.logistica.security.LocalUserDetailsService;
import br.com.bymed.logistica.security.LocalUserPrincipal;
import br.com.bymed.logistica.user.UserAccount;
import br.com.bymed.logistica.user.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifica o comportamento de `SecurityAccessControlTest` e protege os fluxos cobertos por esta suíte.
 */
@WebMvcTest(controllers = {
    SaleLotController.class,
    CategoryController.class,
    ItemController.class,
    DashboardController.class,
    DashboardImportController.class
})
@Import({
    SecurityConfig.class,
    CorsConfig.class,
    CurrentUserContext.class,
    GlobalExceptionHandler.class
})
class SecurityAccessControlTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private LocalUserDetailsService localUserDetailsService;
    @MockitoBean private SaleLotService saleLotService;
    @MockitoBean private CategoryService categoryService;
    @MockitoBean private ItemService itemService;
    @MockitoBean private ItemImportService itemImportService;
    @MockitoBean private DashboardService dashboardService;
    @MockitoBean private DashboardAnalyticsService dashboardAnalyticsService;
    @MockitoBean private DashboardSnapshotAnalyticsService dashboardSnapshotAnalyticsService;
    @MockitoBean private DashboardImportService dashboardImportService;

    private LocalUserPrincipal principal(Long id, String nome, UserRole role) {
        UserAccount account = new UserAccount();
        ReflectionTestUtils.setField(account, "id", id);
        account.setNome(nome);
        account.setEmail("user" + id + "@bymed.com.br");
        account.setRole(role);
        account.setAtivo(true);
        return new LocalUserPrincipal(account);
    }

    @Test
    void gestorNaoPodeConfirmarVenda() throws Exception {
        mockMvc.perform(post("/api/v1/sales/lots/VENDA-001/confirm")
                .with(user(principal(10L, "Gestor", UserRole.GESTOR)))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isForbidden());
    }

    @Test
    void operacionalPodeConfirmarVenda() throws Exception {
        when(saleLotService.confirmarBipagem(eq("VENDA-001"), any()))
            .thenReturn(Map.of("success", true, "barcode", "VENDA-001"));

        mockMvc.perform(post("/api/v1/sales/lots/VENDA-001/confirm")
                .with(user(principal(11L, "Operador", UserRole.OPERACIONAL)))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void administradorComLoginLocalCadastraCategoriaSemNullPointer() throws Exception {
        when(categoryService.create(any(), any())).thenReturn(
            new CategoryResponse(1L, "Cabos", "CB", "#e8ea19", "2026-11-27T10:00:00", "1", true)
        );
        mockMvc.perform(post("/api/v1/categories")
                .with(user(principal(1L, "Admin", UserRole.ADMINISTRADOR)))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Cabos\",\"digitos\":\"CB\",\"cor\":\"#e8ea19\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.digitos").value("CB"));
    }

    @Test
    void operacionalNaoPodeCriarCategoria() throws Exception {
        mockMvc.perform(post("/api/v1/categories")
                .with(user(principal(11L, "Operador", UserRole.OPERACIONAL)))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Cabos\",\"digitos\":\"CB\"}"))
            .andExpect(status().isForbidden());
    }

    @Test
    void itemComValorComercialNegativoEhRejeitado() throws Exception {
        mockMvc.perform(post("/api/v1/items")
                .with(user(principal(1L, "Admin", UserRole.ADMINISTRADOR)))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Sensor\",\"categoria_id\":1,\"letras\":\"SNS\",\"valor_comercial\":-15.50}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void requisicaoNaoAutenticadaRetorna401() throws Exception {
        mockMvc.perform(post("/api/v1/categories")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Cabos\",\"digitos\":\"CB\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void operacionalNaoPodeAcessarDashboards() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/stock")
                .with(user(principal(11L, "Operador", UserRole.OPERACIONAL))))
            .andExpect(status().isForbidden());
    }

    @Test
    void somenteGestaoAutorizadaPodeSolicitarPreviaDaImportacao() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/v1/dashboard-imports/preview")
                .file("file", "not-a-workbook".getBytes())
                .with(user(principal(12L, "Gestor", UserRole.GESTOR)))
                .with(csrf()))
            .andExpect(status().isForbidden());
    }

    @Test
    void administradorPodeSolicitarPreviaDaImportacao() throws Exception {
        when(dashboardImportService.preview(any())).thenReturn(Map.of("status", "FAILED", "preview", Map.of("valid", false)));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/v1/dashboard-imports/preview")
                .file("file", "not-a-workbook".getBytes())
                .with(user(principal(1L, "Admin", UserRole.ADMINISTRADOR)))
                .with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("FAILED"));
    }
}
