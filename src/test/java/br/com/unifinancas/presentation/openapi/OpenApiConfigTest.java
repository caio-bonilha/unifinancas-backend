package br.com.unifinancas.presentation.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.parameters.Parameter;
import org.junit.jupiter.api.Test;

class OpenApiConfigTest {

    private final OpenApiConfig config = new OpenApiConfig();

    @Test
    void declaraEsquemaJwtEHeaderDeAmbiente() {
        OpenAPI openApi = config.unifinancasOpenApi();

        assertThat(openApi.getComponents().getSecuritySchemes()).containsKey(OpenApiConfig.ESQUEMA_JWT);
        assertThat(openApi.getComponents().getParameters().get(OpenApiConfig.PARAMETRO_AMBIENTE).getName())
                .isEqualTo("X-Ambiente-Financeiro-Id");
    }

    @Test
    void rotaDeAuthFicaPublicaESemHeaderDeAmbiente() {
        Operation login = new Operation();
        OpenAPI openApi = comCaminho("/v1/auth/login", new PathItem().post(login));

        config.segurancaETenantPorRota().customise(openApi);

        assertThat(login.getSecurity()).isEmpty();
        assertThat(login.getParameters()).isNull();
    }

    @Test
    void rotaComTenantExigeTokenEHeaderDeAmbiente() {
        Operation listar = new Operation();
        OpenAPI openApi = comCaminho("/v1/lancamentos", new PathItem().get(listar));

        config.segurancaETenantPorRota().customise(openApi);

        assertThat(listar.getSecurity()).hasSize(1);
        assertThat(listar.getSecurity().get(0)).containsKey(OpenApiConfig.ESQUEMA_JWT);
        assertThat(listar.getParameters()).extracting(Parameter::get$ref)
                .containsExactly("#/components/parameters/" + OpenApiConfig.PARAMETRO_AMBIENTE);
    }

    @Test
    void rotaDispensadaDoHeaderExigeSoOToken() {
        Operation aceitar = new Operation();
        OpenAPI openApi = comCaminho("/v1/ambientes/{id}/convites/aceitar", new PathItem().post(aceitar));

        config.segurancaETenantPorRota().customise(openApi);

        assertThat(aceitar.getSecurity()).hasSize(1);
        assertThat(aceitar.getParameters()).isNull();
    }

    private OpenAPI comCaminho(String caminho, PathItem item) {
        return new OpenAPI().paths(new Paths().addPathItem(caminho, item));
    }
}
