package com.example.deviceapi.config;

import io.swagger.v3.oas.models.info.Info;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// wen have one Swagger group per API version, a new version is one more bean next to apiV1
@Configuration
public class OpenApiConfig {

    @Bean
    GroupedOpenApi apiV1() {
        return versionGroup("v1");
    }

    private GroupedOpenApi versionGroup(String version) {
        return GroupedOpenApi.builder()
                .group(version)
                .pathsToMatch("/api/" + version + "/**")
                .addOpenApiCustomizer(openApi -> openApi.info(new Info()
                        .title("Device API")
                        .description("Manage devices")
                        .version(version)))
                .build();
    }
}
