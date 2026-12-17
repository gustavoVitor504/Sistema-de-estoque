package leg.estoque.testsupport;

import leg.estoque.model.Role;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/**
 * Usuários "logados" para os testes @WebMvcTest.
 *
 * O jwt() do spring-security-test coloca a autenticação direto na requisição, sem passar pelo
 * JwtUserConverter (que lê as roles do banco). Por isso as roles precisam ser informadas aqui,
 * senão o jwt() entrega só a authority padrão SCOPE_read e toda rota restrita responderia 403.
 */
public final class Autenticacao {

    private Autenticacao() {
    }

    public static RequestPostProcessor como(Role role, String email) {
        return jwt()
                .jwt(token -> token.subject(email))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    public static RequestPostProcessor comoUser() {
        return como(Role.USER, "user@teste.com");
    }

    public static RequestPostProcessor comoFunc() {
        return como(Role.FUNC, "func@teste.com");
    }

    public static RequestPostProcessor comoAdmin() {
        return como(Role.ADMIN, "admin@teste.com");
    }
}