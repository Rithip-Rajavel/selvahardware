package com.hardware.selvahardware.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class MvcConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(@NonNull ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/");
    }

    @Override
    public void addViewControllers(@NonNull ViewControllerRegistry registry) {
        registry.addViewController("/").setViewName("forward:/index.html");
        String spaPath = "{path:^(?!api$|assets$|swagger-ui$|api-docs$|v3$|error$)[^\\.]+$}";
        registry.addViewController("/" + spaPath)
                .setViewName("forward:/index.html");
        registry.addViewController("/" + spaPath + "/{*remaining}")
                .setViewName("forward:/index.html");
    }
}
