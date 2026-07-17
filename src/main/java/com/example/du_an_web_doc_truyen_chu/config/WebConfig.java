package com.example.du_an_web_doc_truyen_chu.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    @Value("${file.upload.dir:uploads}")
    private String uploadDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String avatarsPath = Paths.get(uploadDir, "avatars").toAbsolutePath().toUri().toString();
        String coversPath = Paths.get(uploadDir, "covers").toAbsolutePath().toUri().toString();

        registry.addResourceHandler("/images/avatars/**")
                .addResourceLocations(avatarsPath)
                .setCachePeriod(3600);

        registry.addResourceHandler("/images/covers/**")
                .addResourceLocations(coversPath)
                .setCachePeriod(3600);
    }
}
