package co.superandes;

import co.superandes.dashboard.controller.DashboardController;
import co.superandes.dashboard.dto.BranchSalesPoint;
import co.superandes.dashboard.dto.DailySalesPoint;
import co.superandes.dashboard.dto.DashboardKpisResponse;
import co.superandes.dashboard.dto.KpiMetricResponse;
import co.superandes.dashboard.dto.TopProductPoint;
import co.superandes.dashboard.service.DashboardService;
import co.superandes.shared.config.SecurityConfig;
import co.superandes.shared.exception.BusinessRuleException;
import co.superandes.shared.exception.GlobalExceptionHandler;
import co.superandes.shared.exception.ResourceNotFoundException;
import co.superandes.shared.service.JwtService;
import co.superandes.shared.service.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DashboardController.class)
@Import({SecurityConfig.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.security.jwt.secret=superandes-clave-jwt-pruebas-con-mas-de-32-bytes!",
        "app.security.jwt.expiration-ms=3600000"
})
class DashboardControllerTest {

    private final MockMvc mockMvc;
    private final JwtService jwtService;

    @MockitoBean
    private DashboardService dashboardService;

    @Autowired
    DashboardControllerTest(MockMvc mockMvc, JwtService jwtService) {
        this.mockMvc = mockMvc;
        this.jwtService = jwtService;
    }

    @Test
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/dashboard/kpis"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void authenticatedUserCanQueryKpisAndThreeChartsWithFilters() throws Exception {
        LocalDate from = LocalDate.of(2026, 11, 1);
        LocalDate to = LocalDate.of(2026, 11, 28);

        when(dashboardService.getKpis(from, to, 1L, "Bebidas")).thenReturn(
                new DashboardKpisResponse(from, to, 1L, "Bebidas", List.of(
                        new KpiMetricResponse(
                                "VENTAS_TOTALES", "Ventas totales", new BigDecimal("500000.00"), "COP",
                                "Suma de ventas", "Σ venta.total", "2026-11-01 a 2026-11-28", "venta", "OK"
                        )
                ))
        );
        when(dashboardService.getSalesByBranch(from, to, 1L, "Bebidas")).thenReturn(List.of(
                new BranchSalesPoint(1L, "Sede Centro", new BigDecimal("500000.00"), 15)
        ));
        when(dashboardService.getDailySales(from, to, 1L, "Bebidas")).thenReturn(List.of(
                new DailySalesPoint(to, new BigDecimal("80000.00"), 3)
        ));
        when(dashboardService.getTopProducts(from, to, 1L, "Bebidas")).thenReturn(List.of(
                new TopProductPoint(25L, "Agua Mineral 1.5L", "Bebidas", 40, new BigDecimal("96000.00"))
        ));

        String gerenteToken = tokenFor(2L, "gerente@superandes.co", "ROLE_GERENTE");

        mockMvc.perform(get("/dashboard/kpis")
                        .param("desde", "2026-11-01")
                        .param("hasta", "2026-11-28")
                        .param("sucursalId", "1")
                        .param("categoria", "Bebidas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kpis[0].key").value("VENTAS_TOTALES"))
                .andExpect(jsonPath("$.kpis[0].value").value(500000.00));

        mockMvc.perform(get("/dashboard/graficos/ventas-sucursal")
                        .param("desde", "2026-11-01")
                        .param("hasta", "2026-11-28")
                        .param("sucursalId", "1")
                        .param("categoria", "Bebidas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].branchName").value("Sede Centro"));

        mockMvc.perform(get("/dashboard/graficos/ventas-diarias")
                        .param("desde", "2026-11-01")
                        .param("hasta", "2026-11-28")
                        .param("sucursalId", "1")
                        .param("categoria", "Bebidas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].salesCount").value(3));

        mockMvc.perform(get("/dashboard/graficos/top-productos")
                        .param("desde", "2026-11-01")
                        .param("hasta", "2026-11-28")
                        .param("sucursalId", "1")
                        .param("categoria", "Bebidas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + gerenteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productName").value("Agua Mineral 1.5L"));
    }

    @Test
    void invalidDatesAndMissingBranchReturnUniformErrors() throws Exception {
        String adminToken = tokenFor(1L, "admin@superandes.co", "ROLE_ADMIN");

        when(dashboardService.getKpis(LocalDate.of(2026, 11, 28), LocalDate.of(2026, 11, 1), null, null))
                .thenThrow(new BusinessRuleException("La fecha 'desde' no puede ser posterior a 'hasta'"));

        mockMvc.perform(get("/dashboard/kpis")
                        .param("desde", "2026-11-28")
                        .param("hasta", "2026-11-01")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        when(dashboardService.getKpis(null, null, 99L, null))
                .thenThrow(new ResourceNotFoundException("Sucursal no encontrada con id: 99"));

        mockMvc.perform(get("/dashboard/kpis")
                        .param("sucursalId", "99")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    private String tokenFor(Long id, String email, String role) {
        return jwtService.generateToken(new UserPrincipal(
                id, email, "", List.of(new SimpleGrantedAuthority(role))
        ));
    }
}
