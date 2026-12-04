package leg.estoque.integration;

import leg.estoque.model.Produto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NotaApiIT extends AbstractIntegrationTest {

    private Produto teclado;

    @BeforeEach
    void popularProduto() {
        teclado = criarProduto("P001", "Teclado", "5.00", 10);
    }

    private int estoqueAtual() {
        return produtoRepository.findById(teclado.getId()).orElseThrow().getEstoque();
    }

    // ---------- POST (emissão) ----------

    @Test
    @DisplayName("POST /api/notas_fiscais/{pedidoId}: emite a nota e baixa o estoque")
    void emitir_deveGerarNotaEBaixarEstoque() throws Exception {
        Long pedidoId = criarPedido(teclado.getId(), 3);

        mockMvc.perform(post("/api/notas_fiscais/{pedidoId}", pedidoId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.pedido_id").value(pedidoId.intValue()))
                .andExpect(jsonPath("$.valor").value(15.00));

        assertEquals(1, notaRepository.count());
        assertEquals(7, estoqueAtual()); // 10 - 3
    }

    @Test
    @DisplayName("POST /api/notas_fiscais/{pedidoId}: 400 ao emitir duas vezes e estoque baixa uma só vez")
    void emitir_pedidoJaPossuiNota() throws Exception {
        Long pedidoId = criarPedido(teclado.getId(), 3);
        emitirNota(pedidoId);

        mockMvc.perform(post("/api/notas_fiscais/{pedidoId}", pedidoId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.mensagem").value("Pedido já possui nota fiscal"));

        assertEquals(1, notaRepository.count());
        assertEquals(7, estoqueAtual());
    }

    @Test
    @DisplayName("POST /api/notas_fiscais/{pedidoId}: 404 quando o pedido não existe")
    void emitir_pedidoInexistente() throws Exception {
        mockMvc.perform(post("/api/notas_fiscais/{pedidoId}", 9999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Pedido não encontrado"));

        assertEquals(0, notaRepository.count());
    }

    @Test
    @DisplayName("POST /api/notas_fiscais/{pedidoId}: estoque esgotado por outra nota retorna 400 e faz rollback")
    void emitir_estoqueInsuficiente_naoAlteraNada() throws Exception {
        // Os dois pedidos são válidos no momento da criação (8 <= 10)...
        Long pedidoA = criarPedido(teclado.getId(), 8);
        Long pedidoB = criarPedido(teclado.getId(), 8);

        // ...mas só o primeiro consegue emitir nota: 10 - 8 = 2 sobram.
        emitirNota(pedidoA);
        assertEquals(2, estoqueAtual());

        mockMvc.perform(post("/api/notas_fiscais/{pedidoId}", pedidoB))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.mensagem").value("Estoque insuficiente: Teclado"));

        assertEquals(1, notaRepository.count());
        assertEquals(2, estoqueAtual());
    }

    // ---------- GET ----------

    @Test
    @DisplayName("GET /api/notas_fiscais/{id}: 200 com a nota emitida")
    void buscarPorId_deveRetornarNota() throws Exception {
        Long pedidoId = criarPedido(teclado.getId(), 3);
        Long notaId = emitirNota(pedidoId);

        mockMvc.perform(get("/api/notas_fiscais/{id}", notaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(notaId.intValue()))
                .andExpect(jsonPath("$.pedido_id").value(pedidoId.intValue()))
                .andExpect(jsonPath("$.valor").value(15.00));
    }

    @Test
    @DisplayName("GET /api/notas_fiscais/{id}: 404 quando não existe")
    void buscarPorId_naoEncontrada() throws Exception {
        mockMvc.perform(get("/api/notas_fiscais/{id}", 9999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Nota fiscal não encontrada"));
    }

    @Test
    @DisplayName("GET /api/notas_fiscais: lista paginada com metadados")
    void listar_comPaginacao() throws Exception {
        emitirNota(criarPedido(teclado.getId(), 2));
        emitirNota(criarPedido(teclado.getId(), 3));

        mockMvc.perform(get("/api/notas_fiscais").param("page", "0").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.page.size").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2));
    }

    @Test
    @DisplayName("GET /api/notas_fiscais: 200 com conteúdo vazio quando não há notas")
    void listar_vazio() throws Exception {
        mockMvc.perform(get("/api/notas_fiscais"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }
}