package leg.estoque.integration;

import leg.estoque.model.Produto;
import leg.estoque.model.User;
import leg.estoque.repository.NotaRepository;
import leg.estoque.repository.PedidoRepository;
import leg.estoque.repository.ProdutoRepository;
import leg.estoque.repository.UserRepository;
import leg.estoque.service.TokenService;
import leg.estoque.testsupport.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base dos testes de integração: sobe a aplicação inteira (security -> controller -> service -> repository)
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

    @Autowired
    protected TokenService tokenService;

    @Autowired
    protected MutableClock relogio;

    protected JdbcTemplate jdbc;

    @Autowired
    void configurarJdbc(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    /**
     * Limpa todas as tabelas (menos o histórico do Flyway) antes de cada teste.
     * Os testes não usam @Transactional, então os commits são reais.
     * O limitador de tentativas de login vive em memória e é compartilhado pelo contexto:
     * sem um "reset", as falhas de um teste bloqueariam o seguinte. Em vez de expor um método
     * de limpeza no limitador, avançamos o relógio de teste além da janela, o que expira
     * todos os bloqueios.
     */
    @BeforeEach
    void limparEstado() {
        relogio.avancar(Duration.ofDays(1));

        List<String> tabelas = jdbc.queryForList(
                "SELECT tablename FROM pg_tables "
                        + "WHERE schemaname = 'public' AND tablename <> 'flyway_schema_history'",
                String.class);

        if (!tabelas.isEmpty()) {
            jdbc.execute("TRUNCATE TABLE " + String.join(", ", tabelas) + " RESTART IDENTITY CASCADE");
        }
    }

    // ---------- autenticação ----------

    /**
     * Gera um token válido para o email informado sem criar o usuário no banco.
     * Serve para os endpoints que só exigem estar autenticado.
     */
    protected String tokenPara(String email) {
        User user = new User();
        user.setId(0L);
        user.setEmail(email);
        user.setUsuario("tester");
        return tokenService.emitir(user);
    }

    /** Executa a requisição autenticada como um usuário qualquer. */
    protected ResultActions autenticado(MockHttpServletRequestBuilder requisicao) throws Exception {
        return autenticadoComo("tester@teste.com", requisicao);
    }

    /** Executa a requisição com o token do email informado (o "sub" do JWT). */
    protected ResultActions autenticadoComo(String email, MockHttpServletRequestBuilder requisicao) throws Exception {
        return mockMvc.perform(requisicao.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenPara(email)));
    }

    // ---------- helpers de dados ----------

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

        String resposta = autenticado(post("/api/pedidos")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return extrairId(resposta);
    }

    /** Emite a nota fiscal de um pedido via API e devolve o id da nota. */
    protected Long emitirNota(Long pedidoId) throws Exception {
        String resposta = autenticado(post("/api/notas_fiscais/{pedidoId}", pedidoId))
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