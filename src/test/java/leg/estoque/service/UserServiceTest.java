package leg.estoque.service;

import leg.estoque.dto.TrocarSenhaUser;
import leg.estoque.exception.NaoEncontrado;
import leg.estoque.model.User;
import leg.estoque.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserService userService;

    // ---------- criar ----------

    @Test
    @DisplayName("criar: deve salvar o usuário e retornar 201")
    void criar_deveSalvarERetornarCreated() {
        User user = mock(User.class);

        ResponseEntity<String> response = userService.criar(user);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals("Usuário criado com sucesso", response.getBody());
        verify(userRepository).save(user);
    }

    // ---------- buscarPorId ----------

    @Test
    @DisplayName("buscarPorId: deve retornar 200 com o usuário quando existir")
    void buscarPorId_deveRetornarUsuario() {
        User user = mock(User.class);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        ResponseEntity<User> response = userService.buscarPorId(1L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(user, response.getBody());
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
    @DisplayName("trocarSenha: deve trocar a senha quando email e senha antiga conferem")
    void trocarSenha_credenciaisCorretas() {
        TrocarSenhaUser dto = new TrocarSenhaUser("a@a.com", "antiga", "nova");
        User existente = mock(User.class);
        when(existente.getEmail()).thenReturn("a@a.com");
        when(existente.getPassword()).thenReturn("antiga");
        when(userRepository.findByEmail("a@a.com")).thenReturn(existente);

        ResponseEntity<String> response = userService.trocarSenha(dto);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("Usuário alterado", response.getBody());
        verify(userRepository).TrocarSenha("a@a.com", "nova");
    }

    @Test
    @DisplayName("trocarSenha: deve retornar 404 quando a senha antiga está incorreta")
    void trocarSenha_senhaAntigaIncorreta() {
        TrocarSenhaUser dto = new TrocarSenhaUser("a@a.com", "errada", "nova");
        User existente = mock(User.class);
        when(existente.getEmail()).thenReturn("a@a.com");
        when(existente.getPassword()).thenReturn("antiga");
        when(userRepository.findByEmail("a@a.com")).thenReturn(existente);

        ResponseEntity<String> response = userService.trocarSenha(dto);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("Usuário não encontrado ou credenciais incorretas", response.getBody());
        verify(userRepository, never()).TrocarSenha(anyString(), anyString());
    }

    @Test
    @DisplayName("trocarSenha: BUG ATUAL - lança NullPointerException quando o email não existe")
    void trocarSenha_emailInexistente_lancaNPE() {
        TrocarSenhaUser dto = new TrocarSenhaUser("x@x.com", "antiga", "nova");
        when(userRepository.findByEmail("x@x.com")).thenReturn(null);

        // O service não verifica null antes de usar "verificacao".
        // Se corrigir o service para retornar 404, troque este teste para
        // validar o HttpStatus.NOT_FOUND no lugar do assertThrows.
        assertThrows(NullPointerException.class, () -> userService.trocarSenha(dto));
        verify(userRepository, never()).TrocarSenha(anyString(), anyString());
    }

    // ---------- deletar ----------

    @Test
    @DisplayName("deletar: deve deletar quando usuário existe e senha confere")
    void deletar_credenciaisCorretas() {
        User user = mock(User.class);
        when(user.getPassword()).thenReturn("123");
        when(userRepository.findByEmail("a@a.com")).thenReturn(user);

        ResponseEntity<String> response = userService.deletar("a@a.com", "123");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("Usuário deletado com sucesso", response.getBody());
        verify(userRepository).delete(user);
    }

    @Test
    @DisplayName("deletar: deve retornar 404 quando a senha está incorreta")
    void deletar_senhaIncorreta() {
        User user = mock(User.class);
        when(user.getPassword()).thenReturn("123");
        when(userRepository.findByEmail("a@a.com")).thenReturn(user);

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
        verify(userRepository, never()).delete(any(User.class));
    }
}