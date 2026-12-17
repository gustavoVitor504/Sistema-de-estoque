package leg.estoque.integration;

import leg.estoque.model.Produto;
import leg.estoque.model.Role;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Arrays;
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
    protected PasswordEncoder passwordEncoder;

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

    // ---------- usuários e autenticação ----------

    /**
     * Cadastra direto no banco, com a senha criptografada como a aplicação faria.
     * Sem roles informadas, o usuário fica só com USER (como no cadastro real).
     */
    protected User criarUsuario(String email, String usuario, String senha, Role... roles) {
        User user = new User();
        user.setEmail(email);
        user.setUsuario(usuario);
        user.setPassword(passwordEncoder.encode(senha));
        if (roles.length == 0) {
            user.getRoles().add(Role.USER);
        } else {
            user.getRoles().addAll(Arrays.asList(roles));
        }
        return userRepository.save(user);
    }

    /** Token válido para o usuário (precisa ter id; não precisa estar salvo no banco). */
    protected String tokenDe(User user) {
        return tokenService.emitir(user);
    }

    /** Usuário de apoio de cada role ("admin@teste.com", "func@teste.com"...), criado na primeira vez. */
    protected User usuarioDeApoio(Role role) {
        String nome = role.name().toLowerCase();
        String email = nome + "@teste.com";
        User existente = userRepository.findByEmail(email);
        return existente != null ? existente : criarUsuario(email, nome, "senha-de-teste", role);
    }

    /** Executa a requisição autenticada como ADMIN (pode tudo): serve aos testes que não tratam de permissão. */
    protected ResultActions autenticado(MockHttpServletRequestBuilder requisicao) throws Exception {
        return autenticadoComo(Role.ADMIN, requisicao);
    }

    /** Executa a requisição com o token de um usuário de apoio que tem a role informada. */
    protected ResultActions autenticadoComo(Role role, MockHttpServletRequestBuilder requisicao) throws Exception {
        return autenticadoComo(usuarioDeApoio(role), requisicao);
    }

    /** Executa a requisição com o token do usuário informado. */
    protected ResultActions autenticadoComo(User user, MockHttpServletRequestBuilder requisicao) throws Exception {
        return mockMvc.perform(requisicao.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenDe(user)));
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