package leg.estoque.integration;

import leg.estoque.model.Produto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PedidoApiIT extends AbstractIntegrationTest {

    private Produto teclado;
    private Produto mouse;

    @BeforeEach
    void popularProdutos() {
        teclado = criarProduto("P001", "Teclado", "5.00", 10);
        mouse = criarProduto("P002", "Mouse", "10.00", 5);
    }

    private int estoqueDe(Produto produto) {
        return produtoRepository.findById(produto.getId()).orElseThrow().getEstoque();
    }

    // ---------- POST ----------

    @Test
    @DisplayName("POST /api/pedidos: cria o pedido, calcula o total e persiste no banco")
    void criar_deveCalcularTotalEPersistir() throws Exception {
        String body = """
                {"itens":[{"produtoId":%d,"quantidade":2},{"produtoId":%d,"quantidade":1}]}
                """.formatted(teclado.getId(), mouse.getId());

        mockMvc.perform(post("/api/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.valor").value(20.00)); // 2 x 5,00 + 1 x 10,00

        assertEquals(1, pedidoRepository.count());
    }

    @Test
    @DisplayName("POST /api/pedidos: criar o pedido não baixa o estoque (só a nota fiscal baixa)")
    void criar_naoAlteraEstoque() throws Exception {
        criarPedido(teclado.getId(), 4);

        assertEquals(10, estoqueDe(teclado));
    }

    @Test
    @DisplayName("POST /api/pedidos: 404 e nada gravado quando o produto não existe")
    void criar_produtoInexistente() throws Exception {
        String body = """
                {"itens":[{"produtoId":9999,"quantidade":1}]}
                """;

        mockMvc.perform(post("/api/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Produto não encontrado"));

        assertEquals(0, pedidoRepository.count());
    }

    @Test
    @DisplayName("POST /api/pedidos: 400 e nada gravado quando o estoque é insuficiente")
    void criar_estoqueInsuficiente() throws Exception {
        String body = """
                {"itens":[{"produtoId":%d,"quantidade":11}]}
                """.formatted(teclado.getId());

        mockMvc.perform(post("/api/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.mensagem").value("Estoque insuficiente: Teclado"));

        assertEquals(0, pedidoRepository.count());
    }

    // ---------- GET ----------

    @Test
    @DisplayName("GET /api/pedidos/{id}: 200 com o pedido salvo")
    void buscarPorId_deveRetornarPedido() throws Exception {
        Long pedidoId = criarPedido(teclado.getId(), 3);

        mockMvc.perform(get("/api/pedidos/{id}", pedidoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(pedidoId.intValue()))
                .andExpect(jsonPath("$.valor").value(15.00));
    }

    @Test
    @DisplayName("GET /api/pedidos/{id}: 404 quando não existe")
    void buscarPorId_naoEncontrado() throws Exception {
        mockMvc.perform(get("/api/pedidos/{id}", 9999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Pedido não encontrado!"));
    }

    @Test
    @DisplayName("GET /api/pedidos: lista paginada com metadados")
    void listar_comPaginacao() throws Exception {
        criarPedido(teclado.getId(), 1);
        criarPedido(teclado.getId(), 2);
        criarPedido(mouse.getId(), 1);

        mockMvc.perform(get("/api/pedidos").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.page.size").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        mockMvc.perform(get("/api/pedidos").param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));
    }

    @Test
    @DisplayName("GET /api/pedidos: 200 com conteúdo vazio quando não há pedidos")
    void listar_vazio() throws Exception {
        mockMvc.perform(get("/api/pedidos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    // ---------- DELETE ----------

    @Test
    @DisplayName("DELETE /api/pedidos/{id}: remove o pedido e seus itens do banco")
    void deletar_deveRemoverPedido() throws Exception {
        Long pedidoId = criarPedido(teclado.getId(), 2);

        mockMvc.perform(delete("/api/pedidos/{id}", pedidoId))
                .andExpect(status().isOk())
                .andExpect(content().string("Pedido deletado com sucesso"));

        assertEquals(0, pedidoRepository.count());
        // o produto não pode ser afetado pela exclusão do pedido
        assertEquals(1, produtoRepository.findAll().stream()
                .filter(p -> p.getId().equals(teclado.getId())).count());
    }

    @Test
    @DisplayName("DELETE /api/pedidos/{id}: 404 quando o pedido não existe")
    void deletar_naoEncontrado() throws Exception {
        mockMvc.perform(delete("/api/pedidos/{id}", 9999))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Pedido não encontrado!"));
    }
}