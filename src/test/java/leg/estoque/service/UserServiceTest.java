package leg.estoque.service;

import leg.estoque.dto.TrocarSenhaUser;
import leg.estoque.dto.UserRequest;
import leg.estoque.dto.UserResponse;
import leg.estoque.exception.CampoDuplicado;
import leg.estoque.exception.NaoEncontrado;
import leg.estoque.model.Role;
import leg.estoque.model.User;
import leg.estoque.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    // ---------- criar ----------

    @Test
    @DisplayName("criar: deve salvar o usuário com a senha criptografada e retornar 201")
    void criar_deveSalvarComSenhaCriptografada() {
        UserRequest request = new UserRequest("a@a.com", "andre", "123");
        when(passwordEncoder.encode("123")).thenReturn("hash123");

        ResponseEntity<String> response = userService.criar(request);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals("Usuário criado com sucesso", response.getBody());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals("a@a.com", captor.getValue().getEmail());
        assertEquals("andre", captor.getValue().getUsuario());
        assertEquals("hash123", captor.getValue().getPassword()); // nunca a senha em texto puro
        assertEquals(Set.of(Role.USER), captor.getValue().getRoles()); // todo cadastro nasce com o menor privilégio
        verify(userRepository).findByEmail("a@a.com");
        verify(userRepository).existsByUsuario("andre");
    }

    @Test
    @DisplayName("criar: deve lançar CampoDuplicado quando o email já existe")
    void criar_emailDuplicado() {
        UserRequest request = new UserRequest("a@a.com", "andre", "123");
        when(userRepository.findByEmail("a@a.com")).thenReturn(mock(User.class));

        CampoDuplicado ex = assertThrows(CampoDuplicado.class, () -> userService.criar(request));

        assertEquals("Email duplicado!", ex.getMessage());
        verify(userRepository, never()).existsByUsuario(anyString());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("criar: deve lançar CampoDuplicado quando o nome de usuário já existe")
    void criar_usuarioDuplicado() {
        UserRequest request = new UserRequest("novo@a.com", "andre", "123");
        when(userRepository.existsByUsuario("andre")).thenReturn(true);

        CampoDuplicado ex = assertThrows(CampoDuplicado.class, () -> userService.criar(request));

        assertEquals("Usuário existente!", ex.getMessage());
        verify(userRepository, never()).save(any(User.class));
    }

    // ---------- buscarPorId ----------

    @Test
    @DisplayName("buscarPorId: deve retornar 200 com UserResponse sem expor a senha")
    void buscarPorId_deveRetornarUserResponse() {
        User user = new User();
        user.setId(1L);
        user.setEmail("a@a.com");
        user.setUsuario("andre");
        user.setPassword("hashSecreto");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        ResponseEntity<UserResponse> response = userService.buscarPorId(1L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(new UserResponse(1L, "a@a.com", "andre"), response.getBody());
        verify(userRepository).findById(1L);
    }

    @Test
    @DisplayName("buscarPorId: deve lançar NaoEncontrado quando não existir")
    void buscarPorId_deveLancarNaoEncontrado() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        NaoEncontrado ex = assertThrows(NaoEncontrado.class, () -> userService.buscarPorId(99L));

        assertEquals("Usuário não encontrado!", ex.getMessage());
    }

    // ---------- trocarSenha ----------

    @Test
    @DisplayName("trocarSenha: deve gravar a nova senha criptografada quando a senha antiga confere")
    void trocarSenha_credenciaisCorretas() {
        TrocarSenhaUser dto = new TrocarSenhaUser( "antiga", "nova");
        User existente = mock(User.class);
        lenient().when(existente.getEmail()).thenReturn("a@a.com");
        when(existente.getPassword()).thenReturn("hashAntigo");
        when(userRepository.findByEmail("a@a.com")).thenReturn(existente);
        when(passwordEncoder.matches("antiga", "hashAntigo")).thenReturn(true);
        when(passwordEncoder.encode("nova")).thenReturn("hashNovo");

        ResponseEntity<String> response = userService.trocarSenha("a@a.com",dto);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("Usuário alterado", response.getBody());
        verify(userRepository).TrocarSenha("a@a.com", "hashNovo");
    }

    @Test
    @DisplayName("trocarSenha: deve retornar 404 e não alterar nada quando a senha antiga está errada")
    void trocarSenha_senhaAntigaIncorreta() {
        TrocarSenhaUser dto = new TrocarSenhaUser( "errada", "nova");
        User existente = mock(User.class);
        lenient().when(existente.getEmail()).thenReturn("a@a.com");
        when(existente.getPassword()).thenReturn("hashAntigo");
        when(userRepository.findByEmail("a@a.com")).thenReturn(existente);
        when(passwordEncoder.matches("errada", "hashAntigo")).thenReturn(false);

        ResponseEntity<String> response = userService.trocarSenha("a@a.com",dto);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("Usuário não encontrado ou credenciais incorretas", response.getBody());
        verify(userRepository, never()).TrocarSenha(anyString(), anyString());
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    @DisplayName("trocarSenha: deve lançar NaoEncontrado quando o email não existe")
    void trocarSenha_emailInexistente_lancaNaoEncontrado() {
        TrocarSenhaUser dto = new TrocarSenhaUser( "antiga", "nova");
        when(userRepository.findByEmail("x@x.com")).thenReturn(null);

        NaoEncontrado ex = assertThrows(NaoEncontrado.class, () -> userService.trocarSenha("x@x.com",dto));

        assertEquals("Usuário com esse email não encontrado!", ex.getMessage());
        verify(userRepository, never()).TrocarSenha(anyString(), anyString());
    }

    // ---------- deletar ----------

    @Test
    @DisplayName("deletar: deve deletar quando o usuário existe e a senha confere")
    void deletar_credenciaisCorretas() {
        User user = mock(User.class);
        when(user.getPassword()).thenReturn("hash123");
        when(userRepository.findByEmail("a@a.com")).thenReturn(user);
        when(passwordEncoder.matches("123", "hash123")).thenReturn(true);

        ResponseEntity<String> response = userService.deletar("a@a.com", "123");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("Usuário deletado com sucesso", response.getBody());
        verify(userRepository).delete(user);
    }

    @Test
    @DisplayName("deletar: deve retornar 404 quando a senha está incorreta")
    void deletar_senhaIncorreta() {
        User user = mock(User.class);
        when(user.getPassword()).thenReturn("hash123");
        when(userRepository.findByEmail("a@a.com")).thenReturn(user);
        when(passwordEncoder.matches("errada", "hash123")).thenReturn(false);

        ResponseEntity<String> response = userService.deletar("a@a.com", "errada");

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("Usuário não encontrado ou credenciais incorretas", response.getBody());
        verify(userRepository, never()).delete(any(User.class));
    }

    @Test
    @DisplayName("deletar: deve retornar 404 quando o usuário não existe")
    void deletar_usuarioInexistente() {
        when(userRepository.findByEmail("x@x.com")).thenReturn(null);

        ResponseEntity<String> response = userService.deletar("x@x.com", "123");

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("Usuário não encontrado ou credenciais incorretas", response.getBody());
        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(userRepository, never()).delete(any(User.class));
    }
}