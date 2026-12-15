package leg.estoque.controller;

import leg.estoque.config.SecurityConfig;
import leg.estoque.dto.UserRequest;
import leg.estoque.dto.UserResponse;
import leg.estoque.exception.CampoDuplicado;
import leg.estoque.exception.NaoEncontrado;
import leg.estoque.dto.TrocarSenhaUser;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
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

    // ---------- POST /api/users ----------

    @Test
    @DisplayName("POST /api/users: 201 e desserializa o corpo em UserRequest")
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

    // ---------- GET /api/users/{id} ----------

    @Test
    @DisplayName("GET /api/users/{id}: 200 com id, email e usuário, sem o campo password")
    void buscarPorId_deveRetornar200SemSenha() throws Exception {
        when(userService.buscarPorId(1L)).thenReturn(
                ResponseEntity.status(HttpStatus.OK).body(new UserResponse(1L, "a@a.com", "andre")));

        mockMvc.perform(get("/api/users/1")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("a@a.com"))
                .andExpect(jsonPath("$.usuario").value("andre"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @DisplayName("GET /api/users/{id}: 404 quando o usuário não existe")
    void buscarPorId_naoEncontrado_deveRetornar404() throws Exception {
        when(userService.buscarPorId(99L)).thenThrow(new NaoEncontrado("Usuário não encontrado!"));

        mockMvc.perform(get("/api/users/99")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Usuário não encontrado!"));
    }

    @Test
    @DisplayName("GET /api/users/{id}: 400 quando o id não é numérico")
    void buscarPorId_idInvalido_deveRetornar400() throws Exception {
        mockMvc.perform(get("/api/users/abc")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com"))))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    // ---------- PUT /api/users ----------

    @Test
    @DisplayName("PUT /api/users: 200 quando as credenciais conferem")
    void trocarSenha_deveRetornar200() throws Exception {
        TrocarSenhaUser dto = new TrocarSenhaUser( "antiga", "nova");
        when(userService.trocarSenha("a@a.com",dto))
                .thenReturn(ResponseEntity.status(HttpStatus.OK).body("Usuário alterado"));

        mockMvc.perform(put("/api/users")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"email":"a@a.com","senhaAntiga":"antiga","senhaNova":"nova"}
                        """))
                .andExpect(status().isOk())
                .andExpect(content().string("Usuário alterado"));

        verify(userService).trocarSenha("a@a.com",dto);
    }

    @Test
    @DisplayName("PUT /api/users: 404 quando as credenciais estão incorretas")
    void trocarSenha_credenciaisIncorretas_deveRetornar404() throws Exception {
        TrocarSenhaUser dto = new TrocarSenhaUser("errada", "nova");
        when(userService.trocarSenha("a@a.com",dto))
                .thenReturn(ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("Usuário não encontrado ou credenciais incorretas"));

        mockMvc.perform(put("/api/users")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"a@a.com","senhaAntiga":"errada","senhaNova":"nova"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Usuário não encontrado ou credenciais incorretas"));
    }

    @Test
    @DisplayName("PUT /api/users: 404 com mensagem quando o email não existe")
    void trocarSenha_emailInexistente_deveRetornar404() throws Exception {
        TrocarSenhaUser dto = new TrocarSenhaUser( "antiga", "nova");
        when(userService.trocarSenha("x@x.com",dto))
                .thenThrow(new NaoEncontrado("Usuário com esse email não encontrado!"));

        mockMvc.perform(put("/api/users")
                        .with(jwt().jwt(jwt -> jwt.subject("x@x.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"x@x.com","senhaAntiga":"antiga","senhaNova":"nova"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Usuário com esse email não encontrado!"));
    }

    @Test
    @DisplayName("PUT /api/users: 400 quando o JSON é inválido")
    void trocarSenha_jsonInvalido_deveRetornar400() throws Exception {
        mockMvc.perform(put("/api/users")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ json quebrado"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    // ---------- DELETE /api/users ----------

    @Test
    @DisplayName("DELETE /api/users: 200 e repassa email e senha ao service")
    void deletarUser_deveRetornar200() throws Exception {
        when(userService.deletar("a@a.com", "123"))
                .thenReturn(ResponseEntity.status(HttpStatus.OK).body("Usuário deletado com sucesso"));

        mockMvc.perform(delete("/api/users")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"a@a.com","password":"123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(content().string("Usuário deletado com sucesso"));

        verify(userService).deletar("a@a.com", "123");
    }

    @Test
    @DisplayName("DELETE /api/users: 404 quando as credenciais estão incorretas")
    void deletarUser_credenciaisIncorretas_deveRetornar404() throws Exception {
        when(userService.deletar("a@a.com", "errada"))
                .thenReturn(ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("Usuário não encontrado ou credenciais incorretas"));

        mockMvc.perform(delete("/api/users")
                        .with(jwt().jwt(jwt -> jwt.subject("a@a.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"a@a.com","password":"errada"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Usuário não encontrado ou credenciais incorretas"));

        verify(userService).deletar("a@a.com", "errada");
    }
}