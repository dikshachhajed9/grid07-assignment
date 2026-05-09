package com.grid07.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Grid07 - API Gateway & Guardrail Engine")
                        .description("""
                            Spring Boot microservice acting as a central API gateway.
                            
                            **Phase 1** — Core REST APIs (Posts, Comments, Likes)
                            **Phase 2** — Redis Virality Engine & Atomic Locks (Horizontal/Vertical/Cooldown caps)
                            **Phase 3** — Smart Batching Notification Engine
                            
                            Swagger UI: http://localhost:8080/swagger-ui.html
                            """)
                        .version("1.0.0")
                        .contact(new Contact().name("Grid07 Intern").email("intern@grid07.io"))
                        .license(new License().name("MIT")));
    }
}
