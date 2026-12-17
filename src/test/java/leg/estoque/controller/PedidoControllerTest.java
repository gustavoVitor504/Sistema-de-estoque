package leg.estoque.controller;

import leg.estoque.config.SecurityConfig;
import leg.estoque.dto.ItemRequest;
import leg.estoque.dto.PedidoRequest;
import leg.estoque.dto.PedidoResponse;
import leg.estoque.exception.EstoqueInsuficiente;
import leg.estoque.exception.NaoEncontrado;
import leg.estoque.security.JwtUserConverter;
import leg.estoque.service.PedidoService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;

import static leg.estoque.testsupport.Autenticacao.*;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PedidoController.class)
@Import(SecurityConfig.class)
class PedidoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private PedidoService pedidoService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private JwtUserConverter jwtUserConverter;

    // ---------- GET /api/pedidos ----------

    @Test
    @DisplayName("GET /api/pedidos: 200 com a página de pedidos")
    void listar_deveRetornar200ComPagina() throws Exception {
        Pageable pageable = PageRequest.of(0, 10);
        when(pedidoService.listar(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(
                new PedidoResponse(1L, new BigDecimal("10.00")),
                new PedidoResponse(2L, new BigDecimal("20.00"))
        ), pageable, 2));

        mockMvc.perform(get("/api/pedidos")
                        .with(comoAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].valor").value(10.00))
                .andExpect(jsonPath("$.content[1].id").value(2))
                .andExpect(jsonPath("$.content[1].valor").value(20.00))
                .andExpect(jsonPath("$.page.size").value(10))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(1));
    }

    @Test
    @DisplayName("GET /api/pedidos: usa page=0 e size=10 por padrão")
    void listar_usaPaginacaoPadrao() throws Exception {
        when(pedidoService.listar(any(Pageable.class)))
                .thenReturn(new PageImpl<PedidoResponse>(List.of(), PageRequest.of(0, 10), 0));

        mockMvc.perform(get("/api/pedidos")
                        .with(comoAdmin()))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(pedidoService).listar(captor.capture());
        assertEquals(0, captor.getValue().getPageNumber());
        assertEquals(10, captor.getValue().getPageSize());
    }

    @Test
    @DisplayName("GET /api/pedidos: repassa page e size informados na query")
    void listar_repassaPageESize() throws Exception {
        when(pedidoService.listar(any(Pageable.class)))
                .thenReturn(new PageImpl<PedidoResponse>(List.of(), PageRequest.of(3, 20), 0));

        mockMvc.perform(get("/api/pedidos").param("page", "3").param("size", "20")
                        .with(comoAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.number").value(3))
                .andExpect(jsonPath("$.page.size").value(20));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(pedidoService).listar(captor.capture());
        assertEquals(3, captor.getValue().getPageNumber());
        assertEquals(20, captor.getValue().getPageSize());
    }

    @Test
    @DisplayName("GET /api/pedidos: 200 com conteúdo vazio")
    void listar_paginaVazia() throws Exception {
        when(pedidoService.listar(any(Pageable.class)))
                .thenReturn(new PageImpl<PedidoResponse>(List.of(), PageRequest.of(0, 10), 0));

        mockMvc.perform(get("/api/pedidos")
                        .with(comoAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    @DisplayName("GET /api/pedidos: 400 quando size não é numérico")
    void listar_sizeInvalido_deveRetornar400() throws Exception {
        mockMvc.perform(get("/api/pedidos").param("size", "muitos")
                        .with(comoAdmin()))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(pedidoService);
    }

    @Test
    @DisplayName("GET /api/pedidos: FUNC pode listar pedidos")
    void listar_func_deveRetornar200() throws Exception {
        when(pedidoService.listar(any(Pageable.class)))
                .thenReturn(new PageImpl<>(
                        List.of(),
                        PageRequest.of(0, 10),
                        0
                ));

        mockMvc.perform(get("/api/pedidos").with(comoFunc()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/pedidos: USER recebe 403")
    void listar_user_deveRetornar403() throws Exception {
        mockMvc.perform(get("/api/pedidos").with(comoUser()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(pedidoService);
    }

    @Test
    @DisplayName("GET /api/pedidos: 401 sem token")
    void listar_semToken_deveRetornar401() throws Exception {
        mockMvc.perform(get("/api/pedidos"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(pedidoService);
    }

    // ---------- GET /api/pedidos/{id} ----------

    @Test
    @DisplayName("GET /api/pedidos/{id}: 200 com o pedido")
    void buscarPorId_deveRetornar200() throws Exception {
        when(pedidoService.buscarPorId(1L)).thenReturn(new PedidoResponse(1L, new BigDecimal("50.00")));

        mockMvc.perform(get("/api/pedidos/1")
                        .with(comoAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.valor").value(50.00));
    }

    @Test
    @DisplayName("GET /api/pedidos/{id}: 404 quando o pedido não existe")
    void buscarPorId_naoEncontrado_deveRetornar404() throws Exception {
        when(pedidoService.buscarPorId(99L)).thenThrow(new NaoEncontrado("Pedido não encontrado!"));

        mockMvc.perform(get("/api/pedidos/99")
                        .with(comoAdmin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Pedido não encontrado!"));
    }

    @Test
    @DisplayName("GET /api/pedidos/{id}: 400 quando o id não é numérico")
    void buscarPorId_idInvalido_deveRetornar400() throws Exception {
        mockMvc.perform(get("/api/pedidos/abc")
                        .with(comoAdmin()))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(pedidoService);
    }

    @Test
    @DisplayName("GET /api/pedidos/{id}: USER recebe 403")
    void buscarPorId_user_deveRetornar403() throws Exception {
        mockMvc.perform(get("/api/pedidos/1").with(comoUser()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(pedidoService);
    }

    // ---------- POST /api/pedidos ----------

    @Test
    @DisplayName("POST /api/pedidos: 201 e desserializa o corpo corretamente")
    void criar_deveRetornar201() throws Exception {
        PedidoRequest request = new PedidoRequest(List.of(new ItemRequest(1L, 2), new ItemRequest(2L, 3)));
        when(pedidoService.criar(any(PedidoRequest.class)))
                .thenReturn(ResponseEntity.status(HttpStatus.CREATED).body(new PedidoResponse(1L, new BigDecimal("40.00"))));

        mockMvc.perform(post("/api/pedidos")
                        .with(comoAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.valor").value(40.00));

        ArgumentCaptor<PedidoRequest> captor = ArgumentCaptor.forClass(PedidoRequest.class);
        verify(pedidoService).criar(captor.capture());
        assertEquals(2, captor.getValue().itens().size());
        assertEquals(1L, captor.getValue().itens().get(0).produtoId());
        assertEquals(2, captor.getValue().itens().get(0).quantidade());
        assertEquals(2L, captor.getValue().itens().get(1).produtoId());
        assertEquals(3, captor.getValue().itens().get(1).quantidade());
    }

    @Test
    @DisplayName("POST /api/pedidos: 404 quando o produto não existe")
    void criar_produtoNaoEncontrado_deveRetornar404() throws Exception {
        PedidoRequest request = new PedidoRequest(List.of(new ItemRequest(99L, 1)));
        when(pedidoService.criar(any(PedidoRequest.class))).thenThrow(new NaoEncontrado("Produto não encontrado"));

        mockMvc.perform(post("/api/pedidos")
                        .with(comoAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Produto não encontrado"));
    }

    @Test
    @DisplayName("POST /api/pedidos: 400 quando o estoque é insuficiente")
    void criar_estoqueInsuficiente_deveRetornar400() throws Exception {
        PedidoRequest request = new PedidoRequest(List.of(new ItemRequest(1L, 100)));
        when(pedidoService.criar(any(PedidoRequest.class)))
                .thenThrow(new EstoqueInsuficiente("Estoque insuficiente: Teclado"));

        mockMvc.perform(post("/api/pedidos")
                        .with(comoAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.mensagem").value("Estoque insuficiente: Teclado"));
    }

    @Test
    @DisplayName("POST /api/pedidos: 400 quando o JSON é inválido")
    void criar_jsonInvalido_deveRetornar400() throws Exception {
        mockMvc.perform(post("/api/pedidos")
                        .with(comoAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ json quebrado"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(pedidoService);
    }

    @Test
    @DisplayName("POST /api/pedidos: 415 quando o Content-Type não é JSON")
    void criar_contentTypeInvalido_deveRetornar415() throws Exception {
        mockMvc.perform(post("/api/pedidos")
                        .with(comoAdmin())
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("qualquer coisa"))
                .andExpect(status().isUnsupportedMediaType());

        verifyNoInteractions(pedidoService);
    }

    @Test
    @DisplayName("POST /api/pedidos: FUNC pode registrar pedido")
    void criar_func_deveRetornar201() throws Exception {
        PedidoRequest request = new PedidoRequest(
                List.of(new ItemRequest(1L, 2))
        );

        when(pedidoService.criar(any(PedidoRequest.class)))
                .thenReturn(ResponseEntity.status(HttpStatus.CREATED)
                        .body(new PedidoResponse(1L, new BigDecimal("40.00"))));

        mockMvc.perform(post("/api/pedidos")
                        .with(comoFunc())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        verify(pedidoService).criar(any(PedidoRequest.class));
    }

    @Test
    @DisplayName("POST /api/pedidos: USER recebe 403")
    void criar_user_deveRetornar403() throws Exception {
        PedidoRequest request = new PedidoRequest(
                List.of(new ItemRequest(1L, 2))
        );

        mockMvc.perform(post("/api/pedidos")
                        .with(comoUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(pedidoService);
    }

    @Test
    @DisplayName("POST /api/pedidos: 401 sem token")
    void criar_semToken_deveRetornar401() throws Exception {
        mockMvc.perform(post("/api/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"itens":[{"produtoId":1,"quantidade":2}]}
                            """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(pedidoService);
    }

    // ---------- DELETE /api/pedidos/{id} ----------

    @Test
    @DisplayName("DELETE /api/pedidos/{id}: 200 quando o pedido existe")
    void deletar_pedidoExiste_deveRetornar200() throws Exception {
        when(pedidoService.deletar(1L))
                .thenReturn(ResponseEntity.status(HttpStatus.OK).body("Pedido deletado com sucesso"));

        mockMvc.perform(delete("/api/pedidos/1")
                        .with(comoAdmin()))
                .andExpect(status().isOk())
                .andExpect(content().string("Pedido deletado com sucesso"));

        verify(pedidoService).deletar(1L);
    }

    @Test
    @DisplayName("DELETE /api/pedidos/{id}: 404 quando o pedido não existe")
    void deletar_pedidoNaoExiste_deveRetornar404() throws Exception {
        when(pedidoService.deletar(99L))
                .thenReturn(ResponseEntity.status(HttpStatus.NOT_FOUND).body("Pedido não encontrado!"));

        mockMvc.perform(delete("/api/pedidos/99")
                        .with(comoAdmin()))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Pedido não encontrado!"));
    }

    @Test
    @DisplayName("DELETE /api/pedidos/{id}: FUNC pode excluir pedido")
    void deletar_func_deveRetornar200() throws Exception {
        when(pedidoService.deletar(1L))
                .thenReturn(ResponseEntity.ok("Pedido deletado com sucesso"));

        mockMvc.perform(delete("/api/pedidos/1").with(comoFunc()))
                .andExpect(status().isOk())
                .andExpect(content().string("Pedido deletado com sucesso"));

        verify(pedidoService).deletar(1L);
    }

    @Test
    @DisplayName("DELETE /api/pedidos/{id}: USER recebe 403")
    void deletar_user_deveRetornar403() throws Exception {
        mockMvc.perform(delete("/api/pedidos/1").with(comoUser()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(pedidoService);
    }
}