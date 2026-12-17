package leg.estoque.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

public class LoginAttemptLimiter {

    private static final int LIMITE_PARA_LIMPEZA = 10_000;

    private record Janela(int falhas , Instant inicio){

    }

    private final ConcurrentHashMap<String, Janela> janelas = new ConcurrentHashMap<>();

    private final Duration duracao;
    private final Clock clock;

    public LoginAttemptLimiter(Duration duracao, Clock clock) {
        this.duracao = duracao;
        this.clock = clock;
    }

    public Duration tempoRestante( String chave , int limite) {
        Janela janela = janelas.get(chave);
        if(janela == null){
            return Duration.ZERO;
        }
        Instant agora = clock.instant();
        Instant fim = janela.inicio().plus(duracao);

        if (!agora.isBefore(fim)){
            janelas.remove(chave , janela);
            return Duration.ZERO;
        }

        return janela.falhas() >= limite ? Duration.between(agora, fim): Duration.ZERO;
    }

    public void registrarFalha(String chave){
        if (janelas.size() > LIMITE_PARA_LIMPEZA){
            removerExpiradas();
        }

        Instant agora = clock.instant();
        janelas.compute(chave , (k,atual) -> {
            if(atual == null || !agora.isBefore(atual.inicio().plus(duracao))) {
                return new Janela(1 , agora);
            }
            return new Janela(atual.falhas() + 1 , atual.inicio());
        });
    }
    public void limpar(String chave) {
        janelas.remove(chave);
    }

    private void removerExpiradas() {
        Instant agora = clock.instant();
        janelas.values().removeIf(j -> !agora.isBefore(j.inicio().plus(duracao)));
    }
}

