package leg.estoque.integration;

import leg.estoque.model.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthApiIT extends AbstractIntegrationTest {

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Value("${jwt.issuer}")
    private String issuer;

    @Value("${jwt.ttl-minutes}")
    private long ttlMinutes;

    @Value("${login.max-tentativas-conta}")
    private int maxConta;

    @Value("${login.max-tentativas-ip}")
    private int maxIp;

    @Value("${login.janela-minutos}")
    private long janelaMinutos;

    // ---------- helpers ----------

    private User criarUsuario(String email, String usuario, String senha) {
        User user = new User();
        user.setEmail(email);
        user.setUsuario(usuario);
        user.setPassword(passwordEncoder.encode(senha));
        return userRepository.save(user);
    }

    private ResultActions login(String email, String senha) throws Exception {
        return login(email, senha, "127.0.0.1");
    }

    private ResultActions login(String email, String senha, String ip) throws Exception {
        String body = """
                {"email":"%s","password":"%s"}
                """.formatted(email, senha);

        return mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                }));
    }

    private void falharVezes(String email, int vezes, String ip) throws Exception {
        for (int i = 0; i < vezes; i++) {
            login(email, "senhaErrada", ip).andExpect(status().isUnauthorized());
        }
    }

    private String extrairToken(String json) {
        Matcher matcher = Pattern.compile("\"accessToken\"\\s*:\\s*\"([^\"]+)\"")
                .matcher(json);

        if (!matcher.find()) {
            throw new IllegalStateException("accessToken não encontrado em: " + json);
        }

        return matcher.group(1);
    }

    // ---------- login ----------

    @Test
    @DisplayName("login: devolve um JWT válido com as claims esperadas e sem senha")
    void login_sucesso() throws Exception {
        User user = criarUsuario("a@a.com", "andre", "123");

        String resposta = login("a@a.com", "123")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(ttlMinutes * 60))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        Jwt jwt = jwtDecoder.decode(extrairToken(resposta)); // valida assinatura, emissor e expiração

        assertNotNull(jwt.getIssuedAt());
        assertNotNull(jwt.getExpiresAt());

        assertEquals("a@a.com", jwt.getSubject());
        assertEquals(issuer, jwt.getClaimAsString("iss"));
        assertEquals(user.getId(), ((Number) jwt.getClaim("uid")).longValue());
        assertEquals("andre", jwt.getClaimAsString("usuario"));
        assertEquals(Duration.ofMinutes(ttlMinutes), Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()));
        assertFalse(jwt.getClaims().containsKey("password"));
    }

    @Test
    @DisplayName("login: o token emitido dá acesso a uma rota protegida")
    void login_tokenAcessaRotaProtegida() throws Exception {
        criarUsuario("a@a.com", "andre", "123");

        String resposta = login("a@a.com", "123").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        mockMvc.perform(get("/api/produtos")
                        .header("Authorization", "Bearer " + extrairToken(resposta)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("login: 401 com mensagem quando a senha está errada")
    void login_senhaErrada() throws Exception {
        criarUsuario("a@a.com", "andre", "123");

        login("a@a.com", "errada")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.mensagem").value("Email ou senha inválidos!"))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    @DisplayName("login: email inexistente dá exatamente a mesma resposta da senha errada")
    void login_emailInexistente() throws Exception {
        login("naoexiste@a.com", "123")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.mensagem").value("Email ou senha inválidos!"));
    }

    @Test
    @DisplayName("login: campos vazios retornam 401")
    void login_camposVazios() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").value("Email ou senha inválidos!"));
    }

    @Test
    @DisplayName("login: JSON inválido retorna 400")
    void login_jsonInvalido() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ json quebrado"))
                .andExpect(status().isBadRequest());
    }

    // ---------- limite de tentativas ----------

    @Test
    @DisplayName("limite: depois de várias falhas a conta é bloqueada com 429 e Retry-After")
    void limite_bloqueiaComRetryAfter() throws Exception {
        criarUsuario("a@a.com", "andre", "123");
        falharVezes("a@a.com", maxConta, "127.0.0.1");

        MvcResult resultado = login("a@a.com", "senhaErrada")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.mensagem").value(containsString("Muitas tentativas")))
                .andExpect(header().exists("Retry-After"))
                .andReturn();

        String valor = resultado.getResponse().getHeader("Retry-After");

        assertNotNull(valor);

        long retryAfter = Long.parseLong(valor);
        assertTrue(retryAfter >= 1 && retryAfter <= janelaMinutos * 60,
                "Retry-After fora do esperado: " + retryAfter);
    }

    @Test
    @DisplayName("limite: com a conta bloqueada, nem a senha correta recebe token")
    void limite_senhaCorretaTambemBloqueada() throws Exception {
        criarUsuario("a@a.com", "andre", "123");
        falharVezes("a@a.com", maxConta, "127.0.0.1");

        login("a@a.com", "123")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    @DisplayName("limite: passada a janela, o login volta a funcionar")
    void limite_liberaAposJanela() throws Exception {
        criarUsuario("a@a.com", "andre", "123");
        falharVezes("a@a.com", maxConta, "127.0.0.1");
        login("a@a.com", "123").andExpect(status().isTooManyRequests());

        relogio.avancar(Duration.ofMinutes(janelaMinutos));

        login("a@a.com", "123").andExpect(status().isOk());
    }

    @Test
    @DisplayName("limite: bloquear um email não bloqueia outro email do mesmo IP")
    void limite_outroEmailContinuaLivre() throws Exception {
        criarUsuario("a@a.com", "andre", "123");
        criarUsuario("b@b.com", "bia", "456");
        falharVezes("a@a.com", maxConta, "127.0.0.1");

        login("b@b.com", "456").andExpect(status().isOk());
    }

    @Test
    @DisplayName("limite: o bloqueio é por IP, outro IP ainda consegue entrar")
    void limite_outroIpContinuaLivre() throws Exception {
        criarUsuario("a@a.com", "andre", "123");
        falharVezes("a@a.com", maxConta, "10.0.0.1");

        login("a@a.com", "123", "10.0.0.1").andExpect(status().isTooManyRequests());
        login("a@a.com", "123", "10.0.0.2").andExpect(status().isOk());
    }

    @Test
    @DisplayName("limite por IP: muitos emails diferentes do mesmo IP bloqueiam o IP")
    void limite_porIp() throws Exception {
        criarUsuario("a@a.com", "andre", "123");

        for (int i = 0; i < maxIp; i++) {
            login("inexistente" + i + "@x.com", "errada").andExpect(status().isUnauthorized());
        }

        login("a@a.com", "123").andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("limite: um login com sucesso zera o contador da conta")
    void limite_sucessoZeraContador() throws Exception {
        criarUsuario("a@a.com", "andre", "123");

        falharVezes("a@a.com", maxConta - 1, "127.0.0.1");
        login("a@a.com", "123").andExpect(status().isOk());

        // sem o reset, estas falhas somariam com as anteriores e a última seria bloqueada
        falharVezes("a@a.com", maxConta - 1, "127.0.0.1");
    }

    @Test
    @DisplayName("limite: o header X-Forwarded-For não permite burlar o bloqueio")
    void limite_xForwardedForNaoBurla() throws Exception {
        criarUsuario("a@a.com", "andre", "123");
        falharVezes("a@a.com", maxConta, "127.0.0.1");

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"a@a.com","password":"123"}
                                """)
                        .header("X-Forwarded-For", "9.9.9.9"))
                .andExpect(status().isTooManyRequests());
    }
}