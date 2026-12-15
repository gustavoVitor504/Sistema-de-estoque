package leg.estoque.config;

import leg.estoque.security.LoginAttemptLimiter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;

@Configuration
public class RateLimitConfig {

    @Bean
    Clock clock(){
        return Clock.systemUTC();
    }

    @Bean
    LoginAttemptLimiter loginAttemptLimiter(Clock clock , @Value("${login.janela-minutos}") long janelaMinutos) {
        return new LoginAttemptLimiter(Duration.ofMinutes(janelaMinutos), clock);
    }
}
