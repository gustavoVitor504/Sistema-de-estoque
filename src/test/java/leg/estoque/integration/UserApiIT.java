package leg.estoque.integration;

import leg.estoque.model.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserApiIT extends AbstractIntegrationTest {

    @Autowired
    private PasswordEncoder passwordEncoder;

    /** Cadastra direto no banco, já com a senha criptografada como a aplicação faria. */
    private User criarUsuario(String email, String usuario, String senha) {
        User user = new User();
        user.setEmail(email);
        user.setUsuario(usuario);
        user.setPassword(passwordEncoder.encode(senha));
        return userRepository.save(user);
    }

    // ---------- POST ----------

    @Test
    @DisplayName("POST /api/users: cria o usuário e grava a senha criptografada")
    void criar_deveGravarSenhaCriptografada() throws Exception {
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

    // ---------- GET ----------

    @Test
    @DisplayName("GET /api/users/{id}: 200 com id, email e usuário, sem expor a senha")
    void buscarPorId_naoExpoeSenha() throws Exception {
        User user = criarUsuario("a@a.com", "andre", "123");

        autenticado(get("/api/users/{id}", user.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.getId().intValue()))
                .andExpect(jsonPath("$.email").value("a@a.com"))
                .andExpect(jsonPath("$.usuario").value("andre"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @DisplayName("GET /api/users/{id}: 404 quando não existe")
    void buscarPorId_naoEncontrado() throws Exception {
        autenticado(get("/api/users/{id}", 9999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Usuário não encontrado!"));
    }

    // ---------- PUT (trocar senha) ----------

    @Test
    @DisplayName("PUT /api/users: grava a nova senha criptografada quando a senha antiga confere")
    void trocarSenha_deveAtualizarNoBanco() throws Exception {
        criarUsuario("a@a.com", "andre", "antiga");

        String json = """
                {"email":"a@a.com","senhaAntiga":"antiga","senhaNova":"nova"}
                """;

        autenticadoComo("a@a.com", put("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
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
        criarUsuario("a@a.com", "andre", "antiga");

        String json = """
                {"email":"a@a.com","senhaAntiga":"errada","senhaNova":"nova"}
                """;

        autenticadoComo("a@a.com", put("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Usuário não encontrado ou credenciais incorretas"));

        String hash = userRepository.findByEmail("a@a.com").getPassword();
        assertTrue(passwordEncoder.matches("antiga", hash));
        assertFalse(passwordEncoder.matches("nova", hash));
    }

    @Test
    @DisplayName("PUT /api/users: 404 com mensagem quando o email não existe")
    void trocarSenha_emailInexistente() throws Exception {
        String json = """
                {"email":"x@x.com","senhaAntiga":"antiga","senhaNova":"nova"}
                """;

        autenticadoComo("a@a.com", put("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Usuário com esse email não encontrado!"));

        assertEquals(0, userRepository.count());
    }

    // ---------- DELETE ----------

    @Test
    @DisplayName("DELETE /api/users: remove o usuário quando a senha confere com o hash")
    void deletar_deveRemoverDoBanco() throws Exception {
        criarUsuario("a@a.com", "andre", "123");

        String json = """
                {"email":"a@a.com","password":"123"}
                """;

        autenticadoComo("a@a.com", delete("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(content().string("Usuário deletado com sucesso"));

        assertNull(userRepository.findByEmail("a@a.com"));
    }

    @Test
    @DisplayName("DELETE /api/users: 404 e usuário mantido quando a senha está errada")
    void deletar_senhaIncorreta() throws Exception {
        criarUsuario("a@a.com", "andre", "123");

        String json = """
                {"email":"a@a.com","password":"errada"}
                """;

        autenticadoComo("a@a.com", delete("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Usuário não encontrado ou credenciais incorretas"));

        assertNotNull(userRepository.findByEmail("a@a.com"));
    }

    @Test
    @DisplayName("DELETE /api/users: 404 quando o email não existe")
    void deletar_emailInexistente() throws Exception {
        String json = """
                {"email":"x@x.com","password":"123"}
                """;

        autenticadoComo("x@x.com", delete("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Usuário não encontrado ou credenciais incorretas"));
    }
}