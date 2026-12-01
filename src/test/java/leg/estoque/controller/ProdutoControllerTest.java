package leg.estoque.controller;

import leg.estoque.exception.NaoEncontrado;
import leg.estoque.model.Produto;
import leg.estoque.service.ProdutoService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProdutoController.class)
class ProdutoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ProdutoService produtoService;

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
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ json quebrado"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(produtoService);
    }

    @Test
    @DisplayName("POST /api/produtos: 415 quando o Content-Type não é JSON")
    void salvar_contentTypeInvalido_deveRetornar415() throws Exception {
        mockMvc.perform(post("/api/produtos")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("qualquer coisa"))
                .andExpect(status().isUnsupportedMediaType());

        verifyNoInteractions(produtoService);
    }

    // ---------- GET /api/produtos ----------

    @Test
    @DisplayName("GET /api/produtos: 200 com a lista de produtos")
    void listar_deveRetornar200ComLista() throws Exception {
        when(produtoService.listar()).thenReturn(List.of(
                criarProduto(1L, "P001", "Teclado", "99.90", 10),
                criarProduto(2L, "P002", "Mouse", "49.90", 5)
        ));

        mockMvc.perform(get("/api/produtos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].codigoProduto").value("P001"))
                .andExpect(jsonPath("$[0].nome").value("Teclado"))
                .andExpect(jsonPath("$[0].preco").value(99.90))
                .andExpect(jsonPath("$[0].estoque").value(10))
                .andExpect(jsonPath("$[1].nome").value("Mouse"));
    }

    @Test
    @DisplayName("GET /api/produtos: 200 com lista vazia")
    void listar_listaVazia() throws Exception {
        when(produtoService.listar()).thenReturn(List.of());

        mockMvc.perform(get("/api/produtos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    // ---------- GET /api/produtos/{id} ----------

    @Test
    @DisplayName("GET /api/produtos/{id}: 200 com o produto")
    void listarPorId_deveRetornar200() throws Exception {
        when(produtoService.listarPorId(1L)).thenReturn(criarProduto(1L, "P001", "Teclado", "99.90", 10));

        mockMvc.perform(get("/api/produtos/1"))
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

        mockMvc.perform(get("/api/produtos/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Produto não encontrado!"));
    }

    @Test
    @DisplayName("GET /api/produtos/{id}: 400 quando o id não é numérico")
    void listarPorId_idInvalido_deveRetornar400() throws Exception {
        mockMvc.perform(get("/api/produtos/abc"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(produtoService);
    }

    // ---------- DELETE /api/produtos/{id} ----------

    @Test
    @DisplayName("DELETE /api/produtos/{id}: 200 com mensagem de sucesso")
    void excluirPorId_deveRetornarMensagem() throws Exception {
        mockMvc.perform(delete("/api/produtos/1"))
                .andExpect(status().isOk())
                .andExpect(content().string("Produto deletado com sucesso"));

        verify(produtoService).excluir(1L);
    }
}