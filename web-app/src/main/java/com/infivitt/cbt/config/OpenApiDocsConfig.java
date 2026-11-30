package com.infivitt.cbt.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Serves the hand-written contract files from api-contracts at {@code /openapi/*.yaml}. Swagger UI
 * (see {@code springdoc.swagger-ui.urls}) renders those files, so the docs people read are exactly
 * the contracts the controllers are compiled against.
 */
@Configuration
public class OpenApiDocsConfig implements WebMvcConfigurer {

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry.addResourceHandler("/openapi/**").addResourceLocations("classpath:/openapi/");
  }
}
