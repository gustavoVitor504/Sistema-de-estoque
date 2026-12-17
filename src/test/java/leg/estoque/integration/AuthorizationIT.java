package leg.estoque.integration;

import leg.estoque.model.Role;
import leg.estoque.model.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Matriz de autorização: para cada endpoint e cada role, a segurança deve permitir ou negar (403).
 * O que importa aqui é só a decisão da segurança: nos casos permitidos, a resposta pode ser
 * 200, 404, 400... desde que NÃO seja 401 nem 403.
 */
class AuthorizationIT extends AbstractIntegrationTest {

    private static final Set<Role> TODOS = Set.of(Role.USER, Role.FUNC, Role.ADMIN);
    private static final Set<Role> EQUIPE = Set.of(Role.FUNC, Role.ADMIN);
    private static final Set<Role> SO_DONO = Set.of(Role.ADMIN);

    private static final String PRODUTO_JSON = """
            {"codigoProduto":"P100","nome":"Headset","preco":99.90,"estoque":7}
            """;
    private static final String PEDIDO_JSON = """
            {"itens":[{"produtoId":9999,"quantidade":1}]}
            """;
    private static final String TROCA_SENHA_JSON = """
            {"senhaAntiga":"errada","senhaNova":"nova"}
            """;
    private static final String EXCLUIR_CONTA_JSON = """
            {"password":"errada"}
            """;

    private record Endpoint(String descricao, HttpMethod metodo, String url, String corpo, Set<Role> permitidos) {
        @Override
        public String toString() {
            return descricao;
        }
    }

    static List<Endpoint> endpoints() {
        return List.of(
                new Endpoint("GET /api/produtos", HttpMethod.GET, "/api/produtos", null, TODOS),
                new Endpoint("POST /api/produtos", HttpMethod.POST, "/api/produtos", PRODUTO_JSON, EQUIPE),
                new Endpoint("DELETE /api/produtos/9999", HttpMethod.DELETE, "/api/produtos/9999", null, EQUIPE),
                new Endpoint("GET /api/pedidos", HttpMethod.GET, "/api/pedidos", null, TODOS),
                new Endpoint("POST /api/pedidos", HttpMethod.POST, "/api/pedidos", PEDIDO_JSON, TODOS),
                new Endpoint("DELETE /api/pedidos/9999", HttpMethod.DELETE, "/api/pedidos/9999", null, EQUIPE),
                new Endpoint("GET /api/notas_fiscais", HttpMethod.GET, "/api/notas_fiscais", null, EQUIPE),
                new Endpoint("POST /api/notas_fiscais/9999", HttpMethod.POST, "/api/notas_fiscais/9999", null, EQUIPE),
                new Endpoint("GET /api/users/9999", HttpMethod.GET, "/api/users/9999", null, SO_DONO),
                new Endpoint("PUT /api/users (própria conta)", HttpMethod.PUT, "/api/users", TROCA_SENHA_JSON, TODOS),
                new Endpoint("DELETE /api/users (própria conta)", HttpMethod.DELETE, "/api/users", EXCLUIR_CONTA_JSON, TODOS),
                new Endpoint("GET /api/admin/qualquer-coisa", HttpMethod.GET, "/api/admin/qualquer-coisa", null, SO_DONO)
        );
    }

    static Stream<Arguments> endpointsEPapeis() {
        return endpoints().stream()
                .flatMap(endpoint -> Arrays.stream(Role.values()).map(role -> Arguments.of(endpoint, role)));
    }

    private MockHttpServletRequestBuilder requisicao(Endpoint endpoint) {
        MockHttpServletRequestBuilder builder = request(endpoint.metodo(), endpoint.url());
        if (endpoint.corpo() != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(endpoint.corpo());
        }
        return builder;
    }

    // ---------- matriz ----------

    @ParameterizedTest(name = "{0} como {1}")
    @MethodSource("endpointsEPapeis")
    @DisplayName("matriz: a role permitida passa pela segurança e as demais recebem 403")
    void matriz(Endpoint endpoint, Role role) throws Exception {
        int status = autenticadoComo(role, requisicao(endpoint)).andReturn().getResponse().getStatus();

        if (endpoint.permitidos().contains(role)) {
            assertNotEquals(401, status, "deveria estar autenticado");
            assertNotEquals(403, status, "a role " + role + " deveria ter permissão");
        } else {
            assertEquals(403, status, "a role " + role + " não deveria ter permissão");
        }
    }

    @ParameterizedTest(name = "{0} sem token")
    @MethodSource("endpoints")
    @DisplayName("sem token: toda rota protegida responde 401")
    void semToken_retorna401(Endpoint endpoint) throws Exception {
        mockMvc.perform(requisicao(endpoint))
                .andExpect(status().isUnauthorized());
    }

    // ---------- as roles vêm do banco, não do token ----------

    @Test
    @DisplayName("rebaixar a role de um usuário vale na hora, mesmo com o token antigo")
    void rebaixarRole_temEfeitoImediato() throws Exception {
        User chefe = criarUsuario("chefe@a.com", "chefe", "123", Role.ADMIN);
        String token = tokenDe(chefe);

        // ADMIN passa pela segurança (404 = o usuário 9999 é que não existe)
        mockMvc.perform(get("/api/users/9999").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());

        User atual = userRepository.findByEmail("chefe@a.com");
        atual.getRoles().clear();
        atual.getRoles().add(Role.USER);
        userRepository.save(atual);

        // o mesmo token, agora sem poder
        mockMvc.perform(get("/api/users/9999").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("usuário apagado: o token que ainda não expirou deixa de funcionar")
    void usuarioApagado_tokenDeixaDeFuncionar() throws Exception {
        User user = criarUsuario("a@a.com", "andre", "123");
        String token = tokenDe(user);

        mockMvc.perform(get("/api/produtos").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        userRepository.deleteById(user.getId());

        mockMvc.perform(get("/api/produtos").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("invalid_token")));
    }

    @Test
    @DisplayName("token válido de um usuário que nunca existiu: 401")
    void tokenDeUsuarioInexistente_retorna401() throws Exception {
        User fantasma = new User();
        fantasma.setId(999L);
        fantasma.setEmail("fantasma@a.com");
        fantasma.setUsuario("fantasma");

        mockMvc.perform(get("/api/produtos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenDe(fantasma)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("usuário sem nenhuma role: só acessa o que exige apenas autenticação")
    void usuarioSemRoles_soAcessaRotasLivres() throws Exception {
        User semRoles = new User();
        semRoles.setEmail("sem@a.com");
        semRoles.setUsuario("sem");
        semRoles.setPassword(passwordEncoder.encode("123"));
        semRoles = userRepository.save(semRoles);
        String token = tokenDe(semRoles);

        mockMvc.perform(get("/api/produtos").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(request(HttpMethod.POST, "/api/produtos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PRODUTO_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }
}