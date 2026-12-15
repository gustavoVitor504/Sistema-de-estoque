package leg.estoque.security;

import leg.estoque.testsupport.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginAttemptLimiterTest {

    private static final Duration JANELA = Duration.ofMinutes(15);

    private MutableClock clock;
    private LoginAttemptLimiter limiter;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-01T12:00:00Z"));
        limiter = new LoginAttemptLimiter(JANELA, clock);
    }

    private void falhar(String chave, int vezes) {
        for (int i = 0; i < vezes; i++) {
            limiter.registrarFalha(chave);
        }
    }

    @Test
    @DisplayName("chave sem falhas não está bloqueada")
    void semFalhas_naoBloqueia() {
        assertTrue(limiter.tempoRestante("a", 5).isZero());
    }

    @Test
    @DisplayName("abaixo do limite não bloqueia")
    void abaixoDoLimite_naoBloqueia() {
        falhar("a", 4);

        assertTrue(limiter.tempoRestante("a", 5).isZero());
    }

    @Test
    @DisplayName("ao atingir o limite bloqueia pelo restante da janela")
    void noLimite_bloqueia() {
        falhar("a", 5);

        assertEquals(JANELA, limiter.tempoRestante("a", 5));
    }

    @Test
    @DisplayName("o tempo restante diminui conforme o tempo passa")
    void tempoRestante_diminui() {
        falhar("a", 5);

        clock.avancar(Duration.ofMinutes(5));

        assertEquals(Duration.ofMinutes(10), limiter.tempoRestante("a", 5));
    }

    @Test
    @DisplayName("quando a janela termina a chave é liberada")
    void aposJanela_libera() {
        falhar("a", 5);

        clock.avancar(JANELA);

        assertTrue(limiter.tempoRestante("a", 5).isZero());
    }

    @Test
    @DisplayName("depois de liberada, o contador recomeça do zero")
    void aposJanela_contadorReinicia() {
        falhar("a", 2);
        clock.avancar(JANELA.plusSeconds(1));

        limiter.registrarFalha("a"); // conta como a 1ª falha de uma janela nova

        assertTrue(limiter.tempoRestante("a", 2).isZero());
    }

    @Test
    @DisplayName("falhas dentro da janela não estendem o bloqueio")
    void falhasNaJanela_naoEstendem() {
        falhar("a", 3);
        clock.avancar(Duration.ofMinutes(10));
        falhar("a", 2);

        // a janela começou na 1ª falha: restam 5 minutos, não 15
        assertEquals(Duration.ofMinutes(5), limiter.tempoRestante("a", 5));
    }

    @Test
    @DisplayName("limpar zera o contador da chave")
    void limpar_zeraContador() {
        falhar("a", 5);

        limiter.limpar("a");

        assertTrue(limiter.tempoRestante("a", 5).isZero());
    }

    @Test
    @DisplayName("chaves diferentes são independentes")
    void chaves_saoIndependentes() {
        falhar("a", 5);

        assertFalse(limiter.tempoRestante("a", 5).isZero());
        assertTrue(limiter.tempoRestante("b", 5).isZero());
    }

    @Test
    @DisplayName("o limite é informado a cada consulta (a mesma chave pode ter limites diferentes)")
    void limite_porConsulta() {
        falhar("a", 3);

        assertFalse(limiter.tempoRestante("a", 3).isZero());
        assertTrue(limiter.tempoRestante("a", 4).isZero());
    }

    @Test
    @DisplayName("registrarFalha conta corretamente com várias threads ao mesmo tempo")
    void registrarFalha_concorrente() throws Exception {
        int threads = 50;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch largada = new CountDownLatch(1);
        List<Future<Object>> tarefas = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            tarefas.add(pool.submit(() -> {
                largada.await();
                limiter.registrarFalha("a");
                return null;
            }));
        }
        largada.countDown();
        for (Future<Object> tarefa : tarefas) {
            tarefa.get(5, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertFalse(limiter.tempoRestante("a", threads).isZero());   // exatamente 50 falhas
        assertTrue(limiter.tempoRestante("a", threads + 1).isZero()); // nenhuma perdida ou a mais
    }
}