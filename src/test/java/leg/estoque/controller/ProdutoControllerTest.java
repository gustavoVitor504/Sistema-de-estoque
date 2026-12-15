package leg.estoque.controller;

import leg.estoque.config.SecurityConfig;
import leg.estoque.exception.NaoEncontrado;
import leg.estoque.model.Produto;
import leg.estoque.service.ProdutoService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProdutoController.class)
@Import(SecurityConfig.class)
class ProdutoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ProdutoService produtoService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private Produto criarProduto(Long id, String codigo, String nome, String preco, int estoque) {
        Produto p = new Produto();
        p.setId(id);
        p.setCodigoProduto(codigo);
        p.setNome(nome);
        p.setPreco(new BigDecimal(preco));
        p.setEstoque(estoque);
        return p;
    }

    // ---------- POST /api/produtos ----------

    @Test
    @DisplayName("POST /api/produtos: 200 com mensagem de sucesso e desserializa o corpo")
    void salvar_deveRetornarMensagem() throws Exception {
        Produto produto = criarProduto(null, "P001", "Teclado", "99.90", 10);

        mockMvc.perform(post("/api/produtos")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(produto)))
                .andExpect(status().isOk())
                .andExpect(content().string("Produto salvo com sucesso"));

        ArgumentCaptor<Produto> captor = ArgumentCaptor.forClass(Produto.class);
        verify(produtoService).salvar(captor.capture());
        assertEquals("P001", captor.getValue().getCodigoProduto());
        assertEquals("Teclado", captor.getValue().getNome());
        assertEquals(0, new BigDecimal("99.90").compareTo(captor.getValue().getPreco()));
        assertEquals(10, captor.getValue().getEstoque());
    }

    @Test
    @DisplayName("POST /api/produtos: 400 quando o JSON é inválido")
    void salvar_jsonInvalido_deveRetornar400() throws Exception {
        mockMvc.perform(post("/api/produtos")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ json quebrado"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(produtoService);
    }

    @Test
    @DisplayName("POST /api/produtos: 415 quando o Content-Type não é JSON")
    void salvar_contentTypeInvalido_deveRetornar415() throws Exception {
        mockMvc.perform(post("/api/produtos")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com")))
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("qualquer coisa"))
                .andExpect(status().isUnsupportedMediaType());

        verifyNoInteractions(produtoService);
    }

    // ---------- GET /api/produtos ----------

    @Test
    @DisplayName("GET /api/produtos: 200 com a página de produtos e metadados")
    void listar_deveRetornar200ComPagina() throws Exception {
        Pageable pageable = PageRequest.of(0, 10);
        when(produtoService.listar(any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(
                        criarProduto(1L, "P001", "Teclado", "99.90", 10),
                        criarProduto(2L, "P002", "Mouse", "49.90", 5)
                ), pageable, 2));

        mockMvc.perform(get("/api/produtos")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].codigoProduto").value("P001"))
                .andExpect(jsonPath("$.content[0].nome").value("Teclado"))
                .andExpect(jsonPath("$.content[0].preco").value(99.90))
                .andExpect(jsonPath("$.content[0].estoque").value(10))
                .andExpect(jsonPath("$.content[1].nome").value("Mouse"))
                .andExpect(jsonPath("$.page.size").value(10))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(1));
    }

    @Test
    @DisplayName("GET /api/produtos: sem parâmetros usa filtros nulos e page=0, size=10")
    void listar_semParametros_usaPadroes() throws Exception {
        when(produtoService.listar(any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<Produto>(List.of(), PageRequest.of(0, 10), 0));

        mockMvc.perform(get("/api/produtos")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com"))))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(produtoService).listar(isNull(), isNull(), isNull(), isNull(), captor.capture());
        assertEquals(0, captor.getValue().getPageNumber());
        assertEquals(10, captor.getValue().getPageSize());
    }

    @Test
    @DisplayName("GET /api/produtos: repassa filtros e paginação da query ao service")
    void listar_comFiltrosEPaginacao() throws Exception {
        when(produtoService.listar(any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(
                        criarProduto(1L, "P001", "Teclado", "99.90", 10)
                ), PageRequest.of(1, 5), 6));

        mockMvc.perform(get("/api/produtos")
                        .param("nome", "tecl")
                        .param("precoMin", "10")
                        .param("precoMax", "200")
                        .param("emEstoque", "true")
                        .param("page", "1")
                        .param("size", "5")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].nome").value("Teclado"))
                .andExpect(jsonPath("$.page.number").value(1))
                .andExpect(jsonPath("$.page.size").value(5))
                .andExpect(jsonPath("$.page.totalElements").value(6))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(produtoService).listar(
                eq("tecl"), eq(new BigDecimal("10")), eq(new BigDecimal("200")), eq(true), captor.capture());
        assertEquals(1, captor.getValue().getPageNumber());
        assertEquals(5, captor.getValue().getPageSize());
    }

    @Test
    @DisplayName("GET /api/produtos: 200 com conteúdo vazio")
    void listar_paginaVazia() throws Exception {
        when(produtoService.listar(any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<Produto>(List.of(), PageRequest.of(0, 10), 0));

        mockMvc.perform(get("/api/produtos").param("nome", "inexistente")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    @DisplayName("GET /api/produtos: 400 quando precoMin não é numérico")
    void listar_precoMinInvalido_deveRetornar400() throws Exception {
        mockMvc.perform(get("/api/produtos").param("precoMin", "abc")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com"))))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(produtoService);
    }

    @Test
    @DisplayName("GET /api/produtos: 400 quando emEstoque não é booleano")
    void listar_emEstoqueInvalido_deveRetornar400() throws Exception {
        mockMvc.perform(get("/api/produtos").param("emEstoque", "talvez")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com"))))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(produtoService);
    }

    // ---------- GET /api/produtos/{id} ----------

    @Test
    @DisplayName("GET /api/produtos/{id}: 200 com o produto")
    void listarPorId_deveRetornar200() throws Exception {
        when(produtoService.listarPorId(1L)).thenReturn(criarProduto(1L, "P001", "Teclado", "99.90", 10));

        mockMvc.perform(get("/api/produtos/1")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.codigoProduto").value("P001"))
                .andExpect(jsonPath("$.nome").value("Teclado"))
                .andExpect(jsonPath("$.preco").value(99.90))
                .andExpect(jsonPath("$.estoque").value(10));
    }

    @Test
    @DisplayName("GET /api/produtos/{id}: 404 quando o produto não existe")
    void listarPorId_naoEncontrado_deveRetornar404() throws Exception {
        when(produtoService.listarPorId(99L)).thenThrow(new NaoEncontrado("Produto não encontrado!"));

        mockMvc.perform(get("/api/produtos/99")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Produto não encontrado!"));
    }

    @Test
    @DisplayName("GET /api/produtos/{id}: 400 quando o id não é numérico")
    void listarPorId_idInvalido_deveRetornar400() throws Exception {
        mockMvc.perform(get("/api/produtos/abc")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com"))))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(produtoService);
    }

    // ---------- DELETE /api/produtos/{id} ----------

    @Test
    @DisplayName("DELETE /api/produtos/{id}: 200 com mensagem de sucesso")
    void excluirPorId_deveRetornarMensagem() throws Exception {
        mockMvc.perform(delete("/api/produtos/1")
                    .with(jwt().jwt(jwt -> jwt.subject("a@a.com"))))
                .andExpect(status().isOk())
                .andExpect(content().string("Produto deletado com sucesso"));

        verify(produtoService).excluir(1L);
    }
}