package com.daktariassist.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AppProperties props;

    public WebConfig(AppProperties props) {
        this.props = props;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // The bundled UI is same-origin. Other origins must be listed in DAKTARI_ALLOWED_ORIGINS.
        if (!props.allowedOrigins().isEmpty()) {
            registry.addMapping("/api/**")
                    .allowedOrigins(props.allowedOrigins().toArray(String[]::new))
                    .allowedMethods("GET", "POST")
                    .allowedHeaders("Content-Type")
                    .maxAge(3600);
        }
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // Old links pointed at /Index.html
        registry.addRedirectViewController("/Index.html", "/");
    }
}
