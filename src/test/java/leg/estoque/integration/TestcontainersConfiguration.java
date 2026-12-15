package leg.estoque.integration;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.postgresql.PostgreSQLContainer;
import leg.estoque.testsupport.MutableClock;

import java.time.Instant;

/**
 * Sobe um Postgres descartável para os testes de integração.
 * O @ServiceConnection faz o Spring Boot apontar o DataSource (e o Flyway)
 * para este container automaticamente, sem precisar de URL/usuário/senha.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer("postgres:17");
    }

    /**
     * Substitui o Clock da aplicação (só nos testes) por um relógio que os testes controlam.
     * O limitador de tentativas usa este relógio, então os testes expiram os bloqueios
     * avançando o tempo, sem precisar de nenhum método de reset no código de produção.
     */
    @Bean
    @Primary
    MutableClock relogioDeTeste() {
        return new MutableClock(Instant.now());
    }
}