package com.investmind.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem.HttpMethod;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";

    @Bean
    public OpenAPI investMindOpenApi() {
        return new OpenAPI()
                .info(
                        new Info()
                                .title("InvestMind API")
                                .version("1.1.0")
                                .description(
                                        "API REST para organização financeira "
                                                + "e gestão de investimentos"
                                )
                                .contact(
                                        new Contact()
                                                .name("InvestMind")
                                                .url(
                                                        "https://github.com/"
                                                                + "MarsolaSara/InvestMind"
                                                )
                                )
                )
                .externalDocs(
                        new ExternalDocumentation()
                                .description("Repositório do projeto")
                                .url(
                                        "https://github.com/"
                                                + "MarsolaSara/InvestMind"
                                )
                )
                .components(
                        new Components().addSecuritySchemes(
                                BEARER_AUTH,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                        )
                );
    }

    @Bean
    public OpenApiCustomizer segurancaDasOperacoes() {
        return openApi -> openApi.getPaths().forEach((caminho, item) ->
                item.readOperationsMap().forEach((metodo, operacao) -> {
                    boolean cadastroPublico = caminho.equals("/api/usuarios")
                            && metodo == HttpMethod.POST;
                    boolean autenticacaoPublica = caminho.startsWith(
                            "/api/auth/"
                    );

                    if (!cadastroPublico && !autenticacaoPublica) {
                        operacao.addSecurityItem(
                                new SecurityRequirement().addList(BEARER_AUTH)
                        );
                    }
                })
        );
    }
}
