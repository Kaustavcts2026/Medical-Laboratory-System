package com.medlab.gateway.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

import java.util.ArrayList;
import java.util.List;

/**
 * Aggregates Swagger docs from all downstream services into one UI at:
 * http://localhost:8080/swagger-ui.html
 *
 * Each service exposes /v3/api-docs and the gateway fetches them all.
 * The SwaggerUI dropdown lets you switch between services.
 */
@Configuration
public class SwaggerConfig {

    @Bean
    @Lazy(false)
    public List<GroupedOpenApi> apis(RouteDefinitionLocator locator) {
        List<GroupedOpenApi> groups = new ArrayList<>();
        locator.getRouteDefinitions()
                .filter(def -> def.getId() != null && !def.getId().startsWith("ReactiveComposite"))
                .subscribe(def -> groups.add(
                        GroupedOpenApi.builder()
                                .group(def.getId())
                                .pathsToMatch("/" + def.getId().replace("-service", "") + "/**",
                                        "/api/**", "/orders/**", "/billing/**",
                                        "/invoices/**", "/payments/**", "/tests/**",
                                        "/inventory/**", "/patient/**", "/auth/**",
                                        "/notification/**")
                                .build()
                ));
        return groups;
    }
}