package leg.estoque.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Informações gerais da documentação e o botão "Authorize" do Swagger UI para o JWT.
 */
@Configuration
public class OpenApiConfig {

    private static final String ESQUEMA_JWT = "bearerAuth";

    @Bean
    OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("API de Estoque")
                        .version("1.0")
                        .description("""
                                Gestão de produtos, pedidos e notas fiscais.

                                **Como testar:** faça login em `POST /api/auth/login`, copie o `accessToken`, \
                                clique em **Authorize** e cole só o token (sem a palavra "Bearer").

                                **Papéis:** USER (consulta e cria pedidos), FUNC (gerencia produtos e emite notas) \
                                e ADMIN (dono, acesso total)."""))
                .components(new Components().addSecuritySchemes(ESQUEMA_JWT,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                // Requisito global: todo endpoint aparece com cadeado.
                // As rotas públicas (login e cadastro) tiram o cadeado com @SecurityRequirements.
                .addSecurityItem(new SecurityRequirement().addList(ESQUEMA_JWT));
    }
}