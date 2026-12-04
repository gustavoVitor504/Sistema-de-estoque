package leg.estoque.integration;

import leg.estoque.model.Produto;
import leg.estoque.repository.NotaRepository;
import leg.estoque.repository.PedidoRepository;
import leg.estoque.repository.ProdutoRepository;
import leg.estoque.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base dos testes de integração: sobe a aplicação inteira (controller -> service -> repository)
 * contra um Postgres real em container, com as migrations do Flyway aplicadas.
 * Todas as classes que herdam dela compartilham o mesmo contexto e o mesmo container.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
abstract class AbstractIntegrationTest {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ProdutoRepository produtoRepository;

    @Autowired
    protected PedidoRepository pedidoRepository;

    @Autowired
    protected NotaRepository notaRepository;

    @Autowired
    protected UserRepository userRepository;

    protected JdbcTemplate jdbc;

    @Autowired
    void configurarJdbc(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    /**
     * Limpa todas as tabelas (menos o histórico do Flyway) antes de cada teste.
     * Os testes não usam @Transactional, então os commits são reais,
     * inclusive os do @Transactional dos services.
     */
    @BeforeEach
    void limparBanco() {
        List<String> tabelas = jdbc.queryForList(
                "SELECT tablename FROM pg_tables "
                        + "WHERE schemaname = 'public' AND tablename <> 'flyway_schema_history'",
                String.class);

        if (!tabelas.isEmpty()) {
            jdbc.execute("TRUNCATE TABLE " + String.join(", ", tabelas) + " RESTART IDENTITY CASCADE");
        }
    }

    // ---------- helpers ----------

    protected Produto criarProduto(String codigo, String nome, String preco, int estoque) {
        Produto produto = new Produto();
        produto.setCodigoProduto(codigo);
        produto.setNome(nome);
        produto.setPreco(new BigDecimal(preco));
        produto.setEstoque(estoque);
        return produtoRepository.save(produto);
    }

    /** Cria um pedido com um único item via API e devolve o id do pedido. */
    protected Long criarPedido(Long produtoId, int quantidade) throws Exception {
        String body = """
                {"itens":[{"produtoId":%d,"quantidade":%d}]}
                """.formatted(produtoId, quantidade);

        String resposta = mockMvc.perform(post("/api/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return extrairId(resposta);
    }

    /** Emite a nota fiscal de um pedido via API e devolve o id da nota. */
    protected Long emitirNota(Long pedidoId) throws Exception {
        String resposta = mockMvc.perform(post("/api/notas_fiscais/{pedidoId}", pedidoId))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return extrairId(resposta);
    }

    protected Long extrairId(String json) {
        Matcher matcher = Pattern.compile("\"id\"\\s*:\\s*(\\d+)").matcher(json);
        if (!matcher.find()) {
            throw new IllegalStateException("Campo id não encontrado em: " + json);
        }
        return Long.valueOf(matcher.group(1));
    }
}