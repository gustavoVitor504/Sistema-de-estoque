package leg.estoque.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasKey;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Garante que a documentação é gerada, descreve os endpoints principais e declara o JWT.
 * Roda no perfil de desenvolvimento, onde a documentação fica ligada (em produção ela é desligada).
 */
class OpenApiIT extends AbstractIntegrationTest {

    @Test
    @DisplayName("/v3/api-docs: acessível sem token, com título e esquema de segurança Bearer JWT")
    void documentacao_declaraTituloEJwt() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.info.title").value("API de Estoque"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
                .andExpect(jsonPath("$.security[0]", hasKey("bearerAuth")));
    }

    @Test
    @DisplayName("/v3/api-docs: descreve os endpoints principais da API")
    void documentacao_descreveOsEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post").exists())
                .andExpect(jsonPath("$.paths['/api/users'].post").exists())
                .andExpect(jsonPath("$.paths['/api/users/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/produtos'].get").exists())
                .andExpect(jsonPath("$.paths['/api/produtos'].post").exists())
                .andExpect(jsonPath("$.paths['/api/pedidos'].get").exists())
                .andExpect(jsonPath("$.paths['/api/notas_fiscais/{pedidoId}'].post").exists());
    }

    @Test
    @DisplayName("/v3/api-docs.yaml: acessível sem token e em formato YAML (não JSON)")
    void documentacaoYaml_estaDisponivelSemToken() throws Exception {
        // O caminho .yaml NÃO é coberto por "/v3/api-docs/**": precisa de uma regra própria no SecurityConfig
        mockMvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("openapi:")))
                .andExpect(content().string(containsString("API de Estoque")));
    }

    @Test
    @DisplayName("Swagger UI: a página abre sem token")
    void swaggerUi_abreSemToken() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }
}