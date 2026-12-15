package leg.estoque.service;

import leg.estoque.dto.LoginRequest;
import leg.estoque.dto.TokenResponse;
import leg.estoque.exception.CredenciaisInvalidas;
import leg.estoque.exception.MuitasTentativas;
import leg.estoque.model.User;
import leg.estoque.repository.UserRepository;
import leg.estoque.security.LoginAttemptLimiter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class AuthService {

    private static final String MSG_CREDENCIAIS_INVALIDAS = "Email ou senha inválidos!";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final LoginAttemptLimiter limiter;
    private final int maxTentativasConta;
    private final int maxTentativasIp;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       TokenService tokenService,
                       LoginAttemptLimiter limiter,
                       @Value("${login.max-tentativas-conta}") int maxTentativasConta,
                       @Value("${login.max-tentativas-ip}") int maxTentativasIp) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.limiter = limiter;
        this.maxTentativasConta = maxTentativasConta;
        this.maxTentativasIp = maxTentativasIp;
    }

    public TokenResponse login(LoginRequest request, String ip) {
        if (request.email() == null || request.email().isBlank()
                || request.password() == null || request.password().isBlank()) {
            throw new CredenciaisInvalidas(MSG_CREDENCIAIS_INVALIDAS);
        }

        // Duas chaves: tentativas num mesmo email vindas de um IP (adivinhar a senha de uma conta)
        // e tentativas totais de um IP (testar muitos emails).
        String chaveConta = "conta:" + ip + "|" + request.email().trim().toLowerCase();
        String chaveIp = "ip:" + ip;

        // O bloqueio vem antes de conferir a senha: com a conta bloqueada,
        // nem a senha certa entra, senão o limite não serviria de nada.
        Duration bloqueio = maior(
                limiter.tempoRestante(chaveConta, maxTentativasConta),
                limiter.tempoRestante(chaveIp, maxTentativasIp));

        if (!bloqueio.isZero()) {
            long segundos = Math.max(1, (long) Math.ceil(bloqueio.toMillis() / 1000.0));
            throw new MuitasTentativas(segundos);
        }

        User user = userRepository.findByEmail(request.email());

        // Mesma resposta (e mesma contagem) para "email não existe" e "senha errada"
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            limiter.registrarFalha(chaveConta);
            limiter.registrarFalha(chaveIp);
            throw new CredenciaisInvalidas(MSG_CREDENCIAIS_INVALIDAS);
        }

        limiter.limpar(chaveConta);
        return new TokenResponse(tokenService.emitir(user), "Bearer", tokenService.segundosDeValidade());
    }

    private static Duration maior(Duration a, Duration b) {
        return a.compareTo(b) >= 0 ? a : b;
    }
}