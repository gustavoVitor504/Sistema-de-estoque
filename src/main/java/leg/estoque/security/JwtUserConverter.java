package leg.estoque.security;

import leg.estoque.model.User;
import leg.estoque.repository.UserRepository;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Transforma o JWT (já validado: assinatura, expiração e emissor) em um usuário autenticado.
 * O token diz QUEM é o usuário (sub). O que ele PODE fazer vem do banco, a cada requisição.
 * Assim, rebaixar ou apagar um usuário vale na hora, em vez de esperar o token expirar,
 * e uma role "forjada" ou desatualizada dentro do token nunca concede nada.
 */
@Component
public class JwtUserConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository userRepository;

    public JwtUserConverter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        User user = userRepository.findByEmail(jwt.getSubject());

        if (user == null) {
            // vira 401 com WWW-Authenticate: Bearer error="invalid_token"
            throw new InvalidBearerTokenException("O usuário deste token não existe mais");
        }

        // O prefixo ROLE_ é o que o hasRole("ADMIN") do Spring espera
        List<GrantedAuthority> authorities = user.getRoles().stream()
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role.name()))
                .toList();

        return new JwtAuthenticationToken(jwt, authorities, user.getEmail());
    }
}