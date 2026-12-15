package leg.estoque.service;

import leg.estoque.model.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
public class TokenService {

    private final JwtEncoder encoder;
    private final String issuer;
    private final long ttlMinutes;

    public TokenService(
            JwtEncoder encoder,
            @Value("${jwt.issuer}") String issuer,
            @Value("${jwt.ttl-minutes}") long ttlMinutes
    ) {
        this.encoder = encoder;
        this.issuer = issuer;
        this.ttlMinutes = ttlMinutes;
    }

    public String emitir(User user) {
        Instant agora = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .issuedAt(agora)
                .expiresAt(agora.plus(Duration.ofMinutes(ttlMinutes)))
                .subject(user.getEmail())
                .claim("uid" , user.getId())
                .claim("usuario" , user.getUsuario())
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        return encoder.encode(JwtEncoderParameters.from(header , claims)).getTokenValue();
    }

    public long segundosDeValidade() {
        return ttlMinutes * 60;
    }
}
