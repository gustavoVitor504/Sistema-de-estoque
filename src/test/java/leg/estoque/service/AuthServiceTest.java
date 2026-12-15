package leg.estoque.service;

import leg.estoque.dto.LoginRequest;
import leg.estoque.dto.TokenResponse;
import leg.estoque.exception.CredenciaisInvalidas;
import leg.estoque.exception.MuitasTentativas;
import leg.estoque.model.User;
import leg.estoque.repository.UserRepository;
import leg.estoque.security.LoginAttemptLimiter;
import leg.estoque.testsupport.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String IP = "10.0.0.1";
    private static final int MAX_CONTA = 3;
    private static final int MAX_IP = 5;
    private static final Duration JANELA = Duration.ofMinutes(15);

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenService tokenService;

    private MutableClock clock;
    private AuthService authService;
    private User user;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-01T12:00:00Z"));
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(JANELA, clock);
        authService = new AuthService(userRepository, passwordEncoder, tokenService, limiter, MAX_CONTA, MAX_IP);

        user = new User();
        user.setId(1L);
        user.setEmail("a@a.com");
        user.setUsuario("andre");
        user.setPassword("hash");
    }

    private LoginRequest login(String email, String senha) {
        return new LoginRequest(email, senha);
    }

    /** Faz uma tentativa com senha errada e confirma que foi recusada como credencial inválida. */
    private void falhar(String email, String ip) {
        assertThrows(CredenciaisInvalidas.class, () -> authService.login(login(email, "errada"), ip));
    }

    // ---------- login ----------

    @Test
    @DisplayName("login: com credenciais corretas devolve o token")
    void login_sucesso() {
        when(userRepository.findByEmail("a@a.com")).thenReturn(user);
        when(passwordEncoder.matches("123", "hash")).thenReturn(true);
        when(tokenService.emitir(user)).thenReturn("jwt-gerado");
        when(tokenService.segundosDeValidade()).thenReturn(3600L);

        TokenResponse resposta = authService.login(login("a@a.com", "123"), IP);

        assertEquals(new TokenResponse("jwt-gerado", "Bearer", 3600L), resposta);
    }

    @Test
    @DisplayName("login: senha errada lança CredenciaisInvalidas e não emite token")
    void login_senhaErrada() {
        when(userRepository.findByEmail("a@a.com")).thenReturn(user);
        when(passwordEncoder.matches("errada", "hash")).thenReturn(false);

        CredenciaisInvalidas ex = assertThrows(CredenciaisInvalidas.class,
                () -> authService.login(login("a@a.com", "errada"), IP));

        assertEquals("Email ou senha inválidos!", ex.getMessage());
        verify(tokenService, never()).emitir(any(User.class));
    }

    @Test
    @DisplayName("login: email inexistente dá a mesma resposta da senha errada")
    void login_emailInexistente() {
        when(userRepository.findByEmail("x@x.com")).thenReturn(null);

        CredenciaisInvalidas ex = assertThrows(CredenciaisInvalidas.class,
                () -> authService.login(login("x@x.com", "123"), IP));

        assertEquals("Email ou senha inválidos!", ex.getMessage());
        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }

    @Test
    @DisplayName("login: email ou senha vazios são recusados sem consultar o banco")
    void login_camposInvalidos() {
        for (LoginRequest requisicao : new LoginRequest[]{
                login(null, "123"), login("   ", "123"), login("a@a.com", null), login("a@a.com", "")}) {
            assertThrows(CredenciaisInvalidas.class, () -> authService.login(requisicao, IP));
        }

        verifyNoInteractions(userRepository);
    }

    // ---------- limite de tentativas ----------

    @Test
    @DisplayName("limite: depois de MAX falhas na conta a tentativa seguinte é bloqueada")
    void limite_bloqueiaAposMaxFalhas() {
        when(userRepository.findByEmail("a@a.com")).thenReturn(user);
        when(passwordEncoder.matches("errada", "hash")).thenReturn(false);

        for (int i = 0; i < MAX_CONTA; i++) {
            falhar("a@a.com", IP);
        }

        MuitasTentativas ex = assertThrows(MuitasTentativas.class,
                () -> authService.login(login("a@a.com", "errada"), IP));

        assertEquals(JANELA.toSeconds(), ex.getSegundos());
        // a tentativa bloqueada não chega a consultar o banco
        verify(userRepository, times(MAX_CONTA)).findByEmail("a@a.com");
    }

    @Test
    @DisplayName("limite: o tempo informado diminui conforme o tempo passa")
    void limite_segundosRestantesDiminuem() {
        when(userRepository.findByEmail("a@a.com")).thenReturn(user);
        when(passwordEncoder.matches("errada", "hash")).thenReturn(false);
        for (int i = 0; i < MAX_CONTA; i++) {
            falhar("a@a.com", IP);
        }

        clock.avancar(Duration.ofMinutes(10));

        MuitasTentativas ex = assertThrows(MuitasTentativas.class,
                () -> authService.login(login("a@a.com", "errada"), IP));
        assertEquals(300, ex.getSegundos());
    }

    @Test
    @DisplayName("limite: com a conta bloqueada, nem a senha correta entra")
    void limite_bloqueiaMesmoComSenhaCorreta() {
        when(userRepository.findByEmail("a@a.com")).thenReturn(user);
        when(passwordEncoder.matches("errada", "hash")).thenReturn(false);
        for (int i = 0; i < MAX_CONTA; i++) {
            falhar("a@a.com", IP);
        }

        assertThrows(MuitasTentativas.class, () -> authService.login(login("a@a.com", "123"), IP));

        verify(passwordEncoder, never()).matches(eq("123"), anyString());
        verify(tokenService, never()).emitir(any(User.class));
    }

    @Test
    @DisplayName("limite: depois da janela o login volta a funcionar")
    void limite_liberaAposJanela() {
        when(userRepository.findByEmail("a@a.com")).thenReturn(user);
        when(passwordEncoder.matches("errada", "hash")).thenReturn(false);
        when(passwordEncoder.matches("123", "hash")).thenReturn(true);
        when(tokenService.emitir(user)).thenReturn("jwt-gerado");
        when(tokenService.segundosDeValidade()).thenReturn(3600L);
        for (int i = 0; i < MAX_CONTA; i++) {
            falhar("a@a.com", IP);
        }

        clock.avancar(JANELA);

        TokenResponse resposta = authService.login(login("a@a.com", "123"), IP);
        assertEquals("jwt-gerado", resposta.accessToken());
    }

    @Test
    @DisplayName("limite: um login com sucesso zera o contador da conta")
    void limite_sucessoZeraContador() {
        when(userRepository.findByEmail("a@a.com")).thenReturn(user);
        when(passwordEncoder.matches("errada", "hash")).thenReturn(false);
        when(passwordEncoder.matches("123", "hash")).thenReturn(true);
        when(tokenService.emitir(user)).thenReturn("jwt-gerado");
        when(tokenService.segundosDeValidade()).thenReturn(3600L);

        falhar("a@a.com", IP);
        falhar("a@a.com", IP);
        authService.login(login("a@a.com", "123"), IP);

        // sem o reset seriam 4 falhas acumuladas e a última seria bloqueada
        falhar("a@a.com", IP);
        falhar("a@a.com", IP);
    }

    @Test
    @DisplayName("limite: bloquear um email não bloqueia outro email do mesmo IP")
    void limite_porConta_eIndependente() {
        when(userRepository.findByEmail("a@a.com")).thenReturn(user);
        when(passwordEncoder.matches("errada", "hash")).thenReturn(false);
        for (int i = 0; i < MAX_CONTA; i++) {
            falhar("a@a.com", IP);
        }

        // b@b.com ainda pode tentar (não existe: o repository devolve null)
        when(userRepository.findByEmail("b@b.com")).thenReturn(null);
        falhar("b@b.com", IP);
    }

    @Test
    @DisplayName("limite: o email é normalizado (maiúsculas e espaços contam como o mesmo email)")
    void limite_normalizaEmail() {
        falhar("A@a.com", IP);
        falhar(" a@a.com", IP);
        falhar("a@A.COM", IP);

        assertThrows(MuitasTentativas.class, () -> authService.login(login("a@a.com", "errada"), IP));
    }

    @Test
    @DisplayName("limite por IP: muitos emails diferentes do mesmo IP bloqueiam o IP todo")
    void limite_porIp_bloqueia() {
        for (int i = 0; i < MAX_IP; i++) {
            falhar("usuario" + i + "@x.com", IP); // cada email falha só uma vez
        }

        assertThrows(MuitasTentativas.class, () -> authService.login(login("a@a.com", "123"), IP));
    }

    @Test
    @DisplayName("limite por IP: outro IP não é afetado")
    void limite_porIp_outroIpLivre() {
        for (int i = 0; i < MAX_IP; i++) {
            falhar("usuario" + i + "@x.com", IP);
        }
        when(userRepository.findByEmail("a@a.com")).thenReturn(user);
        when(passwordEncoder.matches("123", "hash")).thenReturn(true);
        when(tokenService.emitir(user)).thenReturn("jwt-gerado");
        when(tokenService.segundosDeValidade()).thenReturn(3600L);

        TokenResponse resposta = authService.login(login("a@a.com", "123"), "10.0.0.2");

        assertEquals("jwt-gerado", resposta.accessToken());
    }
}