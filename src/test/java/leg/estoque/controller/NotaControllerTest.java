package leg.estoque.controller;

import leg.estoque.config.SecurityConfig;
import leg.estoque.dto.NotaFiscalResponse;
import leg.estoque.exception.EstoqueInsuficiente;
import leg.estoque.exception.NaoEncontrado;
import leg.estoque.security.JwtUserConverter;
import leg.estoque.service.NotaService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static leg.estoque.testsupport.Autenticacao.*;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotaController.class)
@Import(SecurityConfig.class)
class NotaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotaService notaService;

    @MockitoBean
    private JwtDecoder jwtDecoder;


    @MockitoBean
    private JwtUserConverter jwtUserConverter;


    // ---------- POST /api/notas_fiscais/{pedidoId} ----------

    @Test
    @DisplayName("POST /api/notas_fiscais/{pedidoId}: 201 com a nota emitida")
    void emitir_deveRetornar201() throws Exception {
        when(notaService.emitir(10L)).thenReturn(new NotaFiscalResponse(1L, 10L, new BigDecimal("100.00"), LocalDateTime.now()));

        mockMvc.perform(post("/api/notas_fiscais/10").with(comoFunc()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.pedido_id").value(10))
                .andExpect(jsonPath("$.valor").value(100.00));

        verify(notaService).emitir(10L);
    }

    @Test
    @DisplayName("POST /api/notas_fiscais/{pedidoId}: ADMIN também pode emitir")
    void emitir_admin_deveRetornar201() throws Exception {
        when(notaService.emitir(10L)).thenReturn(new NotaFiscalResponse(1L, 10L, new BigDecimal("100.00"), LocalDateTime.now()));

        mockMvc.perform(post("/api/notas_fiscais/10").with(comoAdmin()))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("POST /api/notas_fiscais/{pedidoId}: 404 quando o pedido não existe")
    void emitir_pedidoNaoEncontrado_deveRetornar404() throws Exception {
        when(notaService.emitir(99L)).thenThrow(new NaoEncontrado("Pedido não encontrado"));

        mockMvc.perform(post("/api/notas_fiscais/99").with(comoFunc()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Pedido não encontrado"));
    }

    @Test
    @DisplayName("POST /api/notas_fiscais/{pedidoId}: 400 quando o estoque é insuficiente")
    void emitir_estoqueInsuficiente_deveRetornar400() throws Exception {
        when(notaService.emitir(10L)).thenThrow(new EstoqueInsuficiente("Estoque insuficiente: Mouse"));

        mockMvc.perform(post("/api/notas_fiscais/10").with(comoFunc()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.mensagem").value("Estoque insuficiente: Mouse"));
    }

    @Test
    @DisplayName("POST /api/notas_fiscais/{pedidoId}: 400 quando o id não é numérico")
    void emitir_idInvalido_deveRetornar400() throws Exception {
        mockMvc.perform(post("/api/notas_fiscais/abc").with(comoFunc()))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(notaService);
    }

    @Test
    @DisplayName("POST /api/notas_fiscais/{pedidoId}: USER recebe 403 e a nota não é emitida")
    void emitir_user_deveRetornar403() throws Exception {
        mockMvc.perform(post("/api/notas_fiscais/10").with(comoUser()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(notaService);
    }

    @Test
    @DisplayName("POST /api/notas_fiscais/{pedidoId}: 401 sem token")
    void emitir_semToken_deveRetornar401() throws Exception {
        mockMvc.perform(post("/api/notas_fiscais/10"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(notaService);
    }

    // ---------- GET /api/notas_fiscais ----------

    @Test
    @DisplayName("GET /api/notas_fiscais: 200 com a página de notas e metadados")
    void listar_deveRetornar200ComPagina() throws Exception {
        Pageable pageable = PageRequest.of(0, 10);
        when(notaService.listar(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(
                new NotaFiscalResponse(1L, 10L, new BigDecimal("100.00"), LocalDateTime.now()),
                new NotaFiscalResponse(2L, 20L, new BigDecimal("200.00"), LocalDateTime.now())
        ), pageable, 2));

        mockMvc.perform(get("/api/notas_fiscais").with(comoFunc()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].pedido_id").value(10))
                .andExpect(jsonPath("$.content[1].id").value(2))
                .andExpect(jsonPath("$.content[1].valor").value(200.00))
                .andExpect(jsonPath("$.page.size").value(10))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(1));
    }

    @Test
    @DisplayName("GET /api/notas_fiscais: usa page=0 e size=10 por padrão")
    void listar_usaPaginacaoPadrao() throws Exception {
        when(notaService.listar(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        mockMvc.perform(get("/api/notas_fiscais").with(comoFunc()))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(notaService).listar(captor.capture());
        assertEquals(0, captor.getValue().getPageNumber());
        assertEquals(10, captor.getValue().getPageSize());
    }

    @Test
    @DisplayName("GET /api/notas_fiscais: repassa page e size informados na query")
    void listar_repassaPageESize() throws Exception {
        when(notaService.listar(any(Pageable.class)))
                .thenReturn(new PageImpl<NotaFiscalResponse>(List.of(), PageRequest.of(2, 5), 0));

        mockMvc.perform(get("/api/notas_fiscais").param("page", "2").param("size", "5").with(comoFunc()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.number").value(2))
                .andExpect(jsonPath("$.page.size").value(5));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(notaService).listar(captor.capture());
        assertEquals(2, captor.getValue().getPageNumber());
        assertEquals(5, captor.getValue().getPageSize());
    }

    @Test
    @DisplayName("GET /api/notas_fiscais: 200 com conteúdo vazio")
    void listar_paginaVazia() throws Exception {
        when(notaService.listar(any(Pageable.class)))
                .thenReturn(new PageImpl<NotaFiscalResponse>(List.of(), PageRequest.of(0, 10), 0));

        mockMvc.perform(get("/api/notas_fiscais").with(comoFunc()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    @DisplayName("GET /api/notas_fiscais: 400 quando page não é numérico")
    void listar_pageInvalido_deveRetornar400() throws Exception {
        mockMvc.perform(get("/api/notas_fiscais").param("page", "abc").with(comoFunc()))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(notaService);
    }

    @Test
    @DisplayName("GET /api/notas_fiscais: USER recebe 403 e o service nem é chamado")
    void listar_user_deveRetornar403() throws Exception {
        mockMvc.perform(get("/api/notas_fiscais").with(comoUser()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(notaService);
    }

    @Test
    @DisplayName("GET /api/notas_fiscais: 401 sem token")
    void listar_semToken_deveRetornar401() throws Exception {
        mockMvc.perform(get("/api/notas_fiscais"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(notaService);
    }

    // ---------- GET /api/notas_fiscais/{id} ----------

    @Test
    @DisplayName("GET /api/notas_fiscais/{id}: 200 com a nota")
    void buscarPorId_deveRetornar200() throws Exception {
        when(notaService.buscarPorId(1L)).thenReturn(new NotaFiscalResponse(1L, 10L, new BigDecimal("100.00") , LocalDateTime.now()));

        mockMvc.perform(get("/api/notas_fiscais/1").with(comoFunc()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.pedido_id").value(10))
                .andExpect(jsonPath("$.valor").value(100.00));
    }

    @Test
    @DisplayName("GET /api/notas_fiscais/{id}: 404 quando a nota não existe")
    void buscarPorId_naoEncontrada_deveRetornar404() throws Exception {
        when(notaService.buscarPorId(99L)).thenThrow(new NaoEncontrado("Nota fiscal não encontrada"));

        mockMvc.perform(get("/api/notas_fiscais/99").with(comoFunc()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Nota fiscal não encontrada"));
    }

    @Test
    @DisplayName("GET /api/notas_fiscais/{id}: USER recebe 403")
    void buscarPorId_user_deveRetornar403() throws Exception {
        mockMvc.perform(get("/api/notas_fiscais/1").with(comoUser()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(notaService);
    }
}