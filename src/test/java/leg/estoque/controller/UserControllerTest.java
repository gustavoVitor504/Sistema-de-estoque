package leg.estoque.controller;

import leg.estoque.config.SecurityConfig;
import leg.estoque.dto.UserRequest;
import leg.estoque.dto.UserResponse;
import leg.estoque.exception.CampoDuplicado;
import leg.estoque.exception.NaoEncontrado;
import leg.estoque.dto.TrocarSenhaUser;
import leg.estoque.model.Role;
import leg.estoque.security.JwtUserConverter;
import leg.estoque.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static leg.estoque.testsupport.Autenticacao.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserController.class)
@Import(SecurityConfig.class)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private JwtDecoder jwtDecoder;


    @MockitoBean
    private JwtUserConverter jwtUserConverter;

    // ---------- POST /api/users ----------

    @Test
    @DisplayName("POST /api/users: 201 sem token e desserializa o corpo em UserRequest")
    void criar_deveRetornar201() throws Exception {
        when(userService.criar(any(UserRequest.class)))
                .thenReturn(ResponseEntity.status(HttpStatus.CREATED).body("Usuário criado com sucesso"));

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"a@a.com","usuario":"andre","password":"123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(content().string("Usuário criado com sucesso"));

        ArgumentCaptor<UserRequest> captor = ArgumentCaptor.forClass(UserRequest.class);
        verify(userService).criar(captor.capture());
        assertEquals("a@a.com", captor.getValue().email());
        assertEquals("andre", captor.getValue().usuario());
        assertEquals("123", captor.getValue().password());
    }

    @Test
    @DisplayName("POST /api/users: 409 quando o email já existe")
    void criar_emailDuplicado_deveRetornar409() throws Exception {
        when(userService.criar(any(UserRequest.class))).thenThrow(new CampoDuplicado("Email duplicado!"));

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"a@a.com","usuario":"andre","password":"123"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.mensagem").value("Email duplicado!"));
    }

    @Test
    @DisplayName("POST /api/users: 409 quando o nome de usuário já existe")
    void criar_usuarioDuplicado_deveRetornar409() throws Exception {
        when(userService.criar(any(UserRequest.class))).thenThrow(new CampoDuplicado("Usuário existente!"));

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"novo@a.com","usuario":"andre","password":"123"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.mensagem").value("Usuário existente!"));
    }

    @Test
    @DisplayName("POST /api/users: 400 quando o JSON é inválido")
    void criar_jsonInvalido_deveRetornar400() throws Exception {
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ json quebrado"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("POST /api/users: 415 quando o Content-Type não é JSON")
    void criar_contentTypeInvalido_deveRetornar415() throws Exception {
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("qualquer coisa"))
                .andExpect(status().isUnsupportedMediaType());

        verifyNoInteractions(userService);
    }

    // ---------- GET /api/users/{id} (somente ADMIN) ----------

    @Test
    @DisplayName("GET /api/users/{id}: ADMIN recebe 200 com id, email e usuário, sem o campo password")
    void buscarPorId_admin_deveRetornar200SemSenha() throws Exception {
        when(userService.buscarPorId(1L)).thenReturn(
                ResponseEntity.status(HttpStatus.OK).body(new UserResponse(1L, "a@a.com", "andre")));

        mockMvc.perform(get("/api/users/1").with(comoAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("a@a.com"))
                .andExpect(jsonPath("$.usuario").value("andre"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @DisplayName("GET /api/users/{id}: ADMIN recebe 404 quando o usuário não existe")
    void buscarPorId_naoEncontrado_deveRetornar404() throws Exception {
        when(userService.buscarPorId(99L)).thenThrow(new NaoEncontrado("Usuário não encontrado!"));

        mockMvc.perform(get("/api/users/99").with(comoAdmin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Usuário não encontrado!"));
    }

    @Test
    @DisplayName("GET /api/users/{id}: ADMIN recebe 400 quando o id não é numérico")
    void buscarPorId_idInvalido_deveRetornar400() throws Exception {
        mockMvc.perform(get("/api/users/abc").with(comoAdmin()))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("GET /api/users/{id}: USER recebe 403 e o service nem é chamado")
    void buscarPorId_user_deveRetornar403() throws Exception {
        mockMvc.perform(get("/api/users/1").with(comoUser()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("GET /api/users/{id}: FUNC recebe 403 (só o dono consulta outros usuários)")
    void buscarPorId_func_deveRetornar403() throws Exception {
        mockMvc.perform(get("/api/users/1").with(comoFunc()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("GET /api/users/{id}: 401 sem token")
    void buscarPorId_semToken_deveRetornar401() throws Exception {
        mockMvc.perform(get("/api/users/1"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(userService);
    }

    // ---------- PUT /api/users (a conta é a do token; qualquer role) ----------

    @Test
    @DisplayName("PUT /api/users: 200 e repassa ao service o email do token e as senhas do corpo")
    void trocarSenha_deveRetornar200() throws Exception {
        TrocarSenhaUser dto = new TrocarSenhaUser("antiga", "nova");
        when(userService.trocarSenha("a@a.com", dto))
                .thenReturn(ResponseEntity.status(HttpStatus.OK).body("Usuário alterado"));

        mockMvc.perform(put("/api/users")
                        .with(como(Role.USER, "a@a.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"senhaAntiga":"antiga","senhaNova":"nova"}
                                """))
                .andExpect(status().isOk())
                .andExpect(content().string("Usuário alterado"));

        verify(userService).trocarSenha("a@a.com", dto);
    }

    @Test
    @DisplayName("PUT /api/users: 404 quando a senha antiga está incorreta")
    void trocarSenha_credenciaisIncorretas_deveRetornar404() throws Exception {
        TrocarSenhaUser dto = new TrocarSenhaUser("errada", "nova");
        when(userService.trocarSenha("a@a.com", dto))
                .thenReturn(ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("Usuário não encontrado ou credenciais incorretas"));

        mockMvc.perform(put("/api/users")
                        .with(como(Role.USER, "a@a.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"senhaAntiga":"errada","senhaNova":"nova"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Usuário não encontrado ou credenciais incorretas"));
    }

    @Test
    @DisplayName("PUT /api/users: NaoEncontrado do service vira 404 com a mensagem")
    void trocarSenha_usuarioNaoEncontrado_deveRetornar404() throws Exception {
        TrocarSenhaUser dto = new TrocarSenhaUser("antiga", "nova");
        when(userService.trocarSenha("x@x.com", dto))
                .thenThrow(new NaoEncontrado("Usuário com esse email não encontrado!"));

        mockMvc.perform(put("/api/users")
                        .with(como(Role.USER, "x@x.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"senhaAntiga":"antiga","senhaNova":"nova"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Usuário com esse email não encontrado!"));
    }

    @Test
    @DisplayName("PUT /api/users: 400 quando o JSON é inválido")
    void trocarSenha_jsonInvalido_deveRetornar400() throws Exception {
        mockMvc.perform(put("/api/users")
                        .with(como(Role.USER, "a@a.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ json quebrado"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("PUT /api/users: 401 sem token")
    void trocarSenha_semToken_deveRetornar401() throws Exception {
        mockMvc.perform(put("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"senhaAntiga":"antiga","senhaNova":"nova"}
                                """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(userService);
    }

    // ---------- DELETE /api/users (a conta é a do token; qualquer role) ----------

    @Test
    @DisplayName("DELETE /api/users: 200 e repassa ao service o email do token e a senha do corpo")
    void deletarUser_deveRetornar200() throws Exception {
        when(userService.deletar("a@a.com", "123"))
                .thenReturn(ResponseEntity.status(HttpStatus.OK).body("Usuário deletado com sucesso"));

        mockMvc.perform(delete("/api/users")
                        .with(como(Role.USER, "a@a.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"password":"123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(content().string("Usuário deletado com sucesso"));

        verify(userService).deletar("a@a.com", "123");
    }

    @Test
    @DisplayName("DELETE /api/users: 404 quando a senha está incorreta")
    void deletarUser_credenciaisIncorretas_deveRetornar404() throws Exception {
        when(userService.deletar("a@a.com", "errada"))
                .thenReturn(ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("Usuário não encontrado ou credenciais incorretas"));

        mockMvc.perform(delete("/api/users")
                        .with(como(Role.USER, "a@a.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"password":"errada"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Usuário não encontrado ou credenciais incorretas"));

        verify(userService).deletar("a@a.com", "errada");
    }

    @Test
    @DisplayName("DELETE /api/users: 401 sem token")
    void deletarUser_semToken_deveRetornar401() throws Exception {
        mockMvc.perform(delete("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"password":"123"}
                                """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(userService);
    }
}