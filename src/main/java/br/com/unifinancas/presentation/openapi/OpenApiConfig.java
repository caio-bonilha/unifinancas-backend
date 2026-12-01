package br.com.unifinancas.presentation.openapi;

import br.com.unifinancas.infrastructure.security.TenantContextFilter;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Documentacao OpenAPI/Swagger da API. O springdoc gera rotas e esquemas a
 * partir dos controllers; esta classe acrescenta o que fica fora deles, nos
 * filtros de seguranca: o access token JWT (Bearer) e o header
 * {@code X-Ambiente-Financeiro-Id}. A regra de quais rotas exigem o header e
 * a mesma do {@link TenantContextFilter} - reaproveitada, nao copiada, para a
 * documentacao nao divergir do comportamento real.
 */
@Configuration
public class OpenApiConfig {

    static final String ESQUEMA_JWT = "bearerAuth";
    static final String PARAMETRO_AMBIENTE = "AmbienteFinanceiroId";

    @Bean
    public OpenAPI unifinancasOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("UniFinanças API")
                        .version("v1")
                        .description("API REST do UniFinanças, gestão financeira pessoal e multiambiente. "
                                + "Fora de /v1/auth, as rotas exigem um access token JWT. A maior parte "
                                + "também exige o header X-Ambiente-Financeiro-Id, validado contra um vínculo "
                                + "ATIVO do usuário com aquele Ambiente Financeiro."))
                .components(new Components()
                        .addSecuritySchemes(ESQUEMA_JWT, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT"))
                        .addParameters(PARAMETRO_AMBIENTE, new HeaderParameter()
                                .name(TenantContextFilter.HEADER_AMBIENTE)
                                .required(true)
                                .description("Ambiente Financeiro (tenant) ativo na requisição.")
                                .schema(new StringSchema().format("uuid"))));
    }

    @Bean
    public OpenApiCustomizer segurancaETenantPorRota() {
        return openApi -> openApi.getPaths().forEach((caminho, item) ->
                item.readOperationsMap().forEach((metodo, operacao) -> {
                    if (TenantContextFilter.ehRotaPublica(caminho)) {
                        operacao.setSecurity(List.of());
                        return;
                    }
                    operacao.addSecurityItem(new SecurityRequirement().addList(ESQUEMA_JWT));
                    if (TenantContextFilter.exigeAmbienteAtivo(metodo.name(), caminho)) {
                        operacao.addParametersItem(
                                new Parameter().$ref("#/components/parameters/" + PARAMETRO_AMBIENTE));
                    }
                }));
    }
}
