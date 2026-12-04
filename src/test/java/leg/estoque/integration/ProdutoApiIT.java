package leg.estoque.integration;

import leg.estoque.model.Produto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProdutoApiIT extends AbstractIntegrationTest {

    private Produto teclado;

    @BeforeEach
    void popularProdutos() {
        teclado = criarProduto("P001", "Teclado", "250.00", 10);
        criarProduto("P002", "Mouse", "120.00", 0);
        criarProduto("P003", "Monitor", "900.00", 3);
    }

    // ---------- POST ----------

    @Test
    @DisplayName("POST /api/produtos: deve persistir o produto no banco")
    void salvar_devePersistirNoBanco() throws Exception {
        String json = """
                {"codigoProduto":"P100","nome":"Headset","preco":99.90,"estoque":7}
                """;

        mockMvc.perform(post("/api/produtos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(content().string("Produto salvo com sucesso"));

        List<Produto> produtos = produtoRepository.findAll();
        assertEquals(4, produtos.size());

        Produto salvo = produtos.stream()
                .filter(p -> p.getCodigoProduto().equals("P100"))
                .findFirst()
                .orElseThrow();
        assertEquals("Headset", salvo.getNome());
        assertEquals(0, new BigDecimal("99.90").compareTo(salvo.getPreco()));
        assertEquals(7, salvo.getEstoque());
    }

    // ---------- GET por id ----------

    @Test
    @DisplayName("GET /api/produtos/{id}: 200 com os dados vindos do banco")
    void listarPorId_deveRetornarProduto() throws Exception {
        mockMvc.perform(get("/api/produtos/{id}", teclado.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(teclado.getId().intValue()))
                .andExpect(jsonPath("$.codigoProduto").value("P001"))
                .andExpect(jsonPath("$.nome").value("Teclado"))
                .andExpect(jsonPath("$.preco").value(250.00))
                .andExpect(jsonPath("$.estoque").value(10));
    }

    @Test
    @DisplayName("GET /api/produtos/{id}: 404 com mensagem quando não existe")
    void listarPorId_naoEncontrado() throws Exception {
        mockMvc.perform(get("/api/produtos/{id}", 9999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Produto não encontrado!"));
    }

    // ---------- GET lista (paginação e filtros) ----------

    @Test
    @DisplayName("GET /api/produtos: lista paginada com metadados")
    void listar_comPaginacao() throws Exception {
        mockMvc.perform(get("/api/produtos").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.page.size").value(2))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        mockMvc.perform(get("/api/produtos").param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.page.number").value(1));
    }

    @Test
    @DisplayName("GET /api/produtos?nome=: filtra por nome sem diferenciar maiúsculas")
    void listar_filtraPorNome() throws Exception {
        mockMvc.perform(get("/api/produtos").param("nome", "MOUSE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].nome").value("Mouse"))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    @DisplayName("GET /api/produtos?emEstoque=true: exclui produtos sem estoque")
    void listar_filtraEmEstoque() throws Exception {
        mockMvc.perform(get("/api/produtos").param("emEstoque", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.page.totalElements").value(2));
    }

    @Test
    @DisplayName("GET /api/produtos?precoMin&precoMax: filtra por faixa de preço")
    void listar_filtraPorFaixaDePreco() throws Exception {
        mockMvc.perform(get("/api/produtos").param("precoMin", "200").param("precoMax", "500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].nome").value("Teclado"));
    }

    @Test
    @DisplayName("GET /api/produtos: filtros sem correspondência retornam página vazia")
    void listar_semResultados() throws Exception {
        mockMvc.perform(get("/api/produtos").param("nome", "inexistente"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    // ---------- DELETE ----------

    @Test
    @DisplayName("DELETE /api/produtos/{id}: deve remover o produto do banco")
    void excluir_deveRemoverDoBanco() throws Exception {
        mockMvc.perform(delete("/api/produtos/{id}", teclado.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string("Produto deletado com sucesso"));

        assertFalse(produtoRepository.existsById(teclado.getId()));
        assertEquals(2, produtoRepository.count());
    }
}