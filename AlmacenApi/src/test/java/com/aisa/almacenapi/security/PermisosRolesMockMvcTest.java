package com.aisa.almacenapi.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aisa.almacenapi.entity.Producto;
import com.aisa.almacenapi.entity.Rol;
import com.aisa.almacenapi.entity.Usuario;
import com.aisa.almacenapi.repository.ProductoRepository;
import com.aisa.almacenapi.repository.RolRepository;
import com.aisa.almacenapi.repository.UsuarioRepository;
import jakarta.servlet.Filter;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/**
 * HU-11/HU-12/HU-13 · Las rutas sensibles deben exigir autenticación y el rol adecuado.
 * El Almacenero puede ver el dashboard, pero no el kardex ni los reportes; además no recibe
 * los indicadores económicos desde el servidor.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PermisosRolesMockMvcTest {

    private static final String BEARER = "Bearer ";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    private MockMvc mockMvc;
    private String tokenAdmin;
    private String tokenAlmacenero;
    private Producto producto;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(springSecurityFilterChain)
                .build();
        tokenAdmin = jwtService.generateToken("admin", "ADMINISTRADOR");

        Rol almacenero = rolRepository.findByNombre("ALMACENERO").orElseThrow();
        usuarioRepository.findByUsername("almacenero").orElseGet(() -> usuarioRepository.save(
                Usuario.builder()
                        .nombreCompleto("Almacenero de prueba")
                        .username("almacenero")
                        .password(passwordEncoder.encode("test"))
                        .rol(almacenero)
                        .activo(true)
                        .build()));
        tokenAlmacenero = jwtService.generateToken("almacenero", "ALMACENERO");

        producto = productoRepository.save(Producto.builder()
                .codigo("PERMISOS-MOCKMVC")
                .descripcion("Producto de prueba de permisos")
                .stockMinimo(1)
                .stockActual(BigDecimal.ZERO)
                .costoPromedio(BigDecimal.ZERO)
                .activo(true)
                .build());
    }

    @Test
    void sinTokenLasRutasSensiblesResponden401() throws Exception {
        for (String ruta : new String[] {
                "/api/kardex?productoId=" + producto.getId(),
                "/api/reportes/existencias?formato=PDF",
                "/api/dashboard"}) {
            mockMvc.perform(get(ruta))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.status").value(401));
        }
    }

    @Test
    void almaceneroNoPuedeVerKardexNiReportes() throws Exception {
        mockMvc.perform(get("/api/kardex")
                        .param("productoId", producto.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION, BEARER + tokenAlmacenero))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(
                        "No tienes permisos para acceder a este recurso"));

        mockMvc.perform(get("/api/reportes/existencias")
                        .param("formato", "PDF")
                        .header(HttpHeaders.AUTHORIZATION, BEARER + tokenAlmacenero))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/reportes/movimientos")
                        .param("formato", "EXCEL")
                        .header(HttpHeaders.AUTHORIZATION, BEARER + tokenAlmacenero))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/reportes/kardex")
                        .param("formato", "PDF")
                        .param("productoId", producto.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION, BEARER + tokenAlmacenero))
                .andExpect(status().isForbidden());
    }

    @Test
    void administradorPuedeVerKardexYDescargarReportes() throws Exception {
        mockMvc.perform(get("/api/kardex")
                        .param("productoId", producto.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION, BEARER + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productoId").value(producto.getId()))
                .andExpect(jsonPath("$.lineas").isEmpty());

        MvcResult pdf = mockMvc.perform(get("/api/reportes/existencias")
                        .param("formato", "PDF")
                        .header(HttpHeaders.AUTHORIZATION, BEARER + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("attachment")))
                .andReturn();
        assertThat(pdf.getResponse().getContentAsByteArray()).isNotEmpty();

        mockMvc.perform(get("/api/reportes/existencias")
                        .param("formato", "EXCEL")
                        .header(HttpHeaders.AUTHORIZATION, BEARER + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(content().contentType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
    }

    @Test
    void reporteExistenciasIgnoraRangoDeFechasYSigueDescargando() throws Exception {
        mockMvc.perform(get("/api/reportes/existencias")
                        .param("formato", "PDF")
                        .param("fechaDesde", "2020-01-01")
                        .param("fechaHasta", "2020-01-31")
                        .header(HttpHeaders.AUTHORIZATION, BEARER + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("attachment")));
    }

    @Test
    void dashboardOcultaLosIndicadoresAlAlmacenero() throws Exception {
        mockMvc.perform(get("/api/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, BEARER + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.indicadores.valorInventario").exists())
                .andExpect(jsonPath("$.indicadores.productosActivos").value(1))
                .andExpect(jsonPath("$.alertasStock").isArray());

        mockMvc.perform(get("/api/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, BEARER + tokenAlmacenero))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.indicadores").value(nullValue()))
                .andExpect(jsonPath("$.alertasStock").isArray())                .andExpect(jsonPath("$.ultimosMovimientos").isArray());
    }

    // HU-11 C5: rango invertido devuelve 400 con fieldErrors.fechaDesde.
    @Test
    void kardexConRangoInvertidoDevuelveFieldErrorEnFechaDesde() throws Exception {
        mockMvc.perform(get("/api/kardex")
                        .param("productoId", String.valueOf(producto.getId()))
                        .param("fechaDesde", "2026-12-31")
                        .param("fechaHasta", "2026-12-01")
                        .header(HttpHeaders.AUTHORIZATION, BEARER + tokenAdmin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.fechaDesde").value(
                        "La fecha desde no puede ser posterior a la fecha hasta"));
    }
}