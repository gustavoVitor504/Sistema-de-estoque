package leg.estoque.integration;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Confere que a validação do JWT em cada requisição está mesmo ativa e rejeita tokens inválidos. */
class JwtSecurityIT extends AbstractIntegrationTest {

    @Autowired
    private JwtEncoder jwtEncoder;

    @Value("${jwt.issuer}")
    private String issuer;

    @BeforeEach
    void criarUsuarioDoToken() {
        // Os tokens destes testes têm sub = tester@teste.com. Como as roles vêm do banco,
        // o usuário precisa existir, senão o token válido seria recusado com 401.
        criarUsuario("tester@teste.com", "tester", "123");
    }

    private String gerarToken(JwtEncoder encoder, String emissor, Instant emitidoEm, Instant expiraEm) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(emissor)
                .issuedAt(emitidoEm)
                .expiresAt(expiraEm)
                .subject("tester@teste.com")
                .claim("uid", 1L)
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private String tokenValidoGeradoAgora() {
        Instant agora = Instant.now();
        return gerarToken(jwtEncoder, issuer, agora, agora.plus(Duration.ofHours(1)));
    }

    // ---------- rotas protegidas ----------

    @Test
    @DisplayName("sem token: 401 com o desafio Bearer")
    void semToken_retorna401() throws Exception {
        mockMvc.perform(get("/api/produtos"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, startsWith("Bearer")));
    }

    @Test
    @DisplayName("token válido: a rota protegida responde 200")
    void tokenValido_retorna200() throws Exception {
        mockMvc.perform(get("/api/produtos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenValidoGeradoAgora()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("esquema de autenticação errado (Basic): 401")
    void esquemaErrado_retorna401() throws Exception {
        mockMvc.perform(get("/api/produtos")
                        .header(HttpHeaders.AUTHORIZATION, "Basic dGVzdGU6MTIz"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("token com assinatura adulterada: 401 invalid_token")
    void assinaturaAdulterada_retorna401() throws Exception {
        String[] partes = tokenValidoGeradoAgora().split("\\.");
        char primeira = partes[2].charAt(0);
        // muda o 1º caractere da assinatura (os últimos só mexem em bits de preenchimento)
        partes[2] = (primeira == 'A' ? 'B' : 'A') + partes[2].substring(1);
        String adulterado = String.join(".", partes);

        mockMvc.perform(get("/api/produtos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adulterado))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("invalid_token")));
    }

    @Test
    @DisplayName("token assinado com outra chave: 401")
    void outraChave_retorna401() throws Exception {
        SecretKeySpec outraChave = new SecretKeySpec(
                "outra-chave-secreta-com-mais-de-32-caracteres".getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtEncoder encoderDeOutraChave = new NimbusJwtEncoder(new ImmutableSecret<>(outraChave));
        Instant agora = Instant.now();
        String token = gerarToken(encoderDeOutraChave, issuer, agora, agora.plus(Duration.ofHours(1)));

        mockMvc.perform(get("/api/produtos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("invalid_token")));
    }

    @Test
    @DisplayName("token expirado: 401")
    void tokenExpirado_retorna401() throws Exception {
        Instant agora = Instant.now();
        String expirado = gerarToken(jwtEncoder, issuer,
                agora.minus(Duration.ofHours(2)), agora.minus(Duration.ofHours(1)));

        mockMvc.perform(get("/api/produtos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expirado))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("invalid_token")));
    }

    @Test
    @DisplayName("token com emissor (iss) diferente: 401")
    void emissorErrado_retorna401() throws Exception {
        Instant agora = Instant.now();
        String token = gerarToken(jwtEncoder, "outro-emissor", agora, agora.plus(Duration.ofHours(1)));

        mockMvc.perform(get("/api/produtos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("invalid_token")));
    }

    // ---------- rotas públicas ----------

    @Test
    @DisplayName("cadastro de usuário é público: funciona sem token")
    void cadastro_semToken_retorna201() throws Exception {
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"novo@a.com","usuario":"novo","password":"123"}
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("as demais rotas de usuário exigem token (GET /api/users/{id})")
    void buscarUsuario_semToken_retorna401() throws Exception {
        mockMvc.perform(get("/api/users/1"))
                .andExpect(status().isUnauthorized());
    }
}