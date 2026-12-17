package leg.estoque.integration;

import leg.estoque.model.Role;
import leg.estoque.model.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UserApiIT extends AbstractIntegrationTest {

    @Autowired
    private PasswordEncoder passwordEncoder;

    // ---------- POST ----------

    @Test
    @DisplayName("POST /api/users: cria o usuário com senha criptografada e somente a role USER")
    void criar_senhaCriptografadaEApenasRoleUser() throws Exception {
        String json = """
                {"email":"a@a.com","usuario":"andre","password":"123"}
                """;

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(content().string("Usuário criado com sucesso"));

        User salvo = userRepository.findByEmail("a@a.com");
        assertNotNull(salvo);
        assertEquals("andre", salvo.getUsuario());
        assertNotEquals("123", salvo.getPassword());
        assertTrue(passwordEncoder.matches("123", salvo.getPassword()));
        assertEquals(Set.of(Role.USER), salvo.getRoles());
    }

    @Test
    @DisplayName("POST /api/users: roles enviadas no corpo são ignoradas (ninguém se cadastra como ADMIN)")
    void criar_ignoraRolesEnviadasNoCorpo() throws Exception {
        String json = """
                {"email":"x@x.com","usuario":"x","password":"123","roles":["ADMIN"],"role":"ADMIN"}
                """;

        // O status não importa (201 ignorando os campos extras, ou 400 por campo desconhecido).
        // A regra de segurança é: nunca nascer com uma role além de USER.
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));

        User salvo = userRepository.findByEmail("x@x.com");
        if (salvo != null) {
            assertEquals(Set.of(Role.USER), salvo.getRoles());
        }
    }

    @Test
    @DisplayName("POST /api/users: 409 e nada gravado quando o email já existe")
    void criar_emailDuplicado() throws Exception {
        criarUsuario("a@a.com", "andre", "123");

        String json = """
                {"email":"a@a.com","usuario":"outro","password":"456"}
                """;

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.mensagem").value("Email duplicado!"));

        assertEquals(1, userRepository.count());
        assertEquals("andre", userRepository.findByEmail("a@a.com").getUsuario());
    }

    @Test
    @DisplayName("POST /api/users: 409 e nada gravado quando o nome de usuário já existe")
    void criar_usuarioDuplicado() throws Exception {
        criarUsuario("a@a.com", "andre", "123");

        String json = """
                {"email":"novo@a.com","usuario":"andre","password":"456"}
                """;

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.mensagem").value("Usuário existente!"));

        assertEquals(1, userRepository.count());
        assertNull(userRepository.findByEmail("novo@a.com"));
    }

    @Test
    @DisplayName("POST /api/users: com email e usuário duplicados, o erro reportado é o do email")
    void criar_emailEUsuarioDuplicados_reportaEmailPrimeiro() throws Exception {
        criarUsuario("a@a.com", "andre", "123");

        String json = """
                {"email":"a@a.com","usuario":"andre","password":"456"}
                """;

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("Email duplicado!"));

        assertEquals(1, userRepository.count());
    }

    // ---------- GET /api/users/{id} (somente o dono, ADMIN) ----------

    @Test
    @DisplayName("GET /api/users/{id}: ADMIN recebe id, email e usuário, sem expor a senha")
    void buscarPorId_admin() throws Exception {
        User alvo = criarUsuario("a@a.com", "andre", "123");

        autenticadoComo(Role.ADMIN, get("/api/users/{id}", alvo.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(alvo.getId().intValue()))
                .andExpect(jsonPath("$.email").value("a@a.com"))
                .andExpect(jsonPath("$.usuario").value("andre"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @DisplayName("GET /api/users/{id}: ADMIN recebe 404 quando o usuário não existe")
    void buscarPorId_naoEncontrado() throws Exception {
        autenticadoComo(Role.ADMIN, get("/api/users/{id}", 9999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Usuário não encontrado!"));
    }

    @Test
    @DisplayName("GET /api/users/{id}: USER recebe 403")
    void buscarPorId_user_retorna403() throws Exception {
        User alvo = criarUsuario("a@a.com", "andre", "123");

        autenticadoComo(Role.USER, get("/api/users/{id}", alvo.getId()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/users/{id}: FUNC recebe 403 (só o dono consulta outros usuários)")
    void buscarPorId_func_retorna403() throws Exception {
        User alvo = criarUsuario("a@a.com", "andre", "123");

        autenticadoComo(Role.FUNC, get("/api/users/{id}", alvo.getId()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/users/{id}: sem token recebe 401")
    void buscarPorId_semToken_retorna401() throws Exception {
        User alvo = criarUsuario("a@a.com", "andre", "123");

        mockMvc.perform(get("/api/users/{id}", alvo.getId()))
                .andExpect(status().isUnauthorized());
    }

    // ---------- PUT /api/users (a conta é a do token) ----------

    @Test
    @DisplayName("PUT /api/users: grava a nova senha criptografada na conta do token")
    void trocarSenha_deveAtualizarNoBanco() throws Exception {
        User user = criarUsuario("a@a.com", "andre", "antiga");

        autenticadoComo(user, put("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"senhaAntiga":"antiga","senhaNova":"nova"}
                        """))
                .andExpect(status().isOk())
                .andExpect(content().string("Usuário alterado"));

        String hash = userRepository.findByEmail("a@a.com").getPassword();
        assertNotEquals("nova", hash);
        assertTrue(passwordEncoder.matches("nova", hash));
        assertFalse(passwordEncoder.matches("antiga", hash));
    }

    @Test
    @DisplayName("PUT /api/users: 404 e senha intacta quando a senha antiga está errada")
    void trocarSenha_senhaAntigaIncorreta() throws Exception {
        User user = criarUsuario("a@a.com", "andre", "antiga");

        autenticadoComo(user, put("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"senhaAntiga":"errada","senhaNova":"nova"}
                        """))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Usuário não encontrado ou credenciais incorretas"));

        String hash = userRepository.findByEmail("a@a.com").getPassword();
        assertTrue(passwordEncoder.matches("antiga", hash));
        assertFalse(passwordEncoder.matches("nova", hash));
    }

    @Test
    @DisplayName("PUT /api/users: um email enviado no corpo não faz trocar a senha de outra conta")
    void trocarSenha_ignoraEmailDoCorpo() throws Exception {
        criarUsuario("vitima@a.com", "vitima", "senhaDaVitima");
        User atacante = criarUsuario("atacante@a.com", "atacante", "atacante123");

        // O status não importa. O que não pode acontecer é a vítima ser alterada.
        autenticadoComo(atacante, put("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"vitima@a.com","senhaAntiga":"atacante123","senhaNova":"hackeada"}
                        """));

        String hashDaVitima = userRepository.findByEmail("vitima@a.com").getPassword();
        assertTrue(passwordEncoder.matches("senhaDaVitima", hashDaVitima));
    }

    @Test
    @DisplayName("PUT /api/users: 401 quando o usuário do token não existe mais")
    void trocarSenha_tokenDeUsuarioInexistente() throws Exception {
        User fantasma = new User();
        fantasma.setId(999L);
        fantasma.setEmail("fantasma@a.com");
        fantasma.setUsuario("fantasma");

        autenticadoComo(fantasma, put("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"senhaAntiga":"antiga","senhaNova":"nova"}
                        """))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("invalid_token")));
    }

    @Test
    @DisplayName("PUT /api/users: 401 sem token")
    void trocarSenha_semToken() throws Exception {
        mockMvc.perform(put("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"senhaAntiga":"antiga","senhaNova":"nova"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    // ---------- DELETE /api/users (a conta é a do token) ----------

    @Test
    @DisplayName("DELETE /api/users: remove a conta do token quando a senha confere")
    void deletar_deveRemoverDoBanco() throws Exception {
        User user = criarUsuario("a@a.com", "andre", "123");

        autenticadoComo(user, delete("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"password":"123"}
                        """))
                .andExpect(status().isOk())
                .andExpect(content().string("Usuário deletado com sucesso"));

        assertNull(userRepository.findByEmail("a@a.com"));
    }

    @Test
    @DisplayName("DELETE /api/users: depois de apagar a conta, o token antigo deixa de valer")
    void deletar_tokenAntigoDeixaDeValer() throws Exception {
        User user = criarUsuario("a@a.com", "andre", "123");

        autenticadoComo(user, delete("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"password":"123"}
                        """))
                .andExpect(status().isOk());

        autenticadoComo(user, get("/api/produtos"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("DELETE /api/users: 404 e conta mantida quando a senha está errada")
    void deletar_senhaIncorreta() throws Exception {
        User user = criarUsuario("a@a.com", "andre", "123");

        autenticadoComo(user, delete("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"password":"errada"}
                        """))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Usuário não encontrado ou credenciais incorretas"));

        assertNotNull(userRepository.findByEmail("a@a.com"));
    }

    @Test
    @DisplayName("DELETE /api/users: um email enviado no corpo não faz apagar a conta de outra pessoa")
    void deletar_ignoraEmailDoCorpo() throws Exception {
        criarUsuario("vitima@a.com", "vitima", "senhaDaVitima");
        User atacante = criarUsuario("atacante@a.com", "atacante", "atacante123");

        // O status não importa. O que não pode acontecer é a vítima ser apagada.
        autenticadoComo(atacante, delete("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"vitima@a.com","password":"atacante123"}
                        """));

        assertNotNull(userRepository.findByEmail("vitima@a.com"));
    }

    @Test
    @DisplayName("DELETE /api/users: 401 sem token")
    void deletar_semToken() throws Exception {
        mockMvc.perform(delete("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"password":"123"}
                                """))
                .andExpect(status().isUnauthorized());
    }
}