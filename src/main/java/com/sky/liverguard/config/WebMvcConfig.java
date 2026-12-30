package com.sky.liverguard.config;

import com.sky.liverguard.auth.AuthInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.concurrent.TimeUnit;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;

    public WebMvcConfig(AuthInterceptor authInterceptor) {
        this.authInterceptor = authInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns(
                        "/api/v1/auth/me",
                        "/api/v1/auth/logout",
                        "/api/v1/assets/**",
                        "/api/v1/shares",
                        "/api/v1/shares/**",
                        "/api/hub/**"
                );
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Vite hashed assets can be aggressively cached by browsers and proxies.
        registry.addResourceHandler("/assets/**")
                .addResourceLocations(
                        "file:/app/static/assets/",
                        "file:./web/dist/assets/",
                        "classpath:/static/assets/"
                )
                .setCacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic().immutable());

        registry.addResourceHandler("/index.html")
                .addResourceLocations(
                        "file:/app/static/",
                        "file:./web/dist/",
                        "classpath:/static/"
                )
                .setCacheControl(CacheControl.noStore());
    }
}
