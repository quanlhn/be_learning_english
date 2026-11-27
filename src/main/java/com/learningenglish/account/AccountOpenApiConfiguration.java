package com.learningenglish.account;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class AccountOpenApiConfiguration {

    @Bean
    @org.springframework.core.annotation.Order(0)
    OpenApiCustomizer accountApiDocumentation() {
        return api -> {
            // Logout is implemented by the security filter, so MVC cannot discover it.
            api.path("/api/auth/logout", new PathItem().post(new Operation().operationId("logout")
                    .summary("Invalidate the current session")
                    .addSecurityItem(new SecurityRequirement().addList("session"))
                    .responses(new ApiResponses().addApiResponse("204", new ApiResponse().description("Logged out"))
                            .addApiResponse("403", new ApiResponse().description("Missing or invalid CSRF token")))));
            api.getPaths().forEach((path, item) -> {
                if (path.startsWith("/api/") && !path.equals("/api/telegram/webhook")) {
                    item.readOperationsMap().forEach((method, operation) -> {
                        if (method == PathItem.HttpMethod.POST || method == PathItem.HttpMethod.PUT
                                || method == PathItem.HttpMethod.PATCH || method == PathItem.HttpMethod.DELETE) {
                            operation.addParametersItem(new Parameter().name("X-CSRF-TOKEN").in("header")
                                    .required(true).description("Fetch from GET /api/auth/csrf; refresh after login/logout")
                                    .schema(new StringSchema()));
                        }
                    });
                }
            });
        };
    }
}
