package com.yun.aiinterview.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 仅用于前端 SPA 路由回退（Vue Router history 模式），不涉及登录鉴权。
 * 鉴权仍由 SecurityConfig + JwtAuthenticationFilter 负责。
 */
@Configuration
public class SpaRouteConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/login").setViewName("forward:/index.html");
        registry.addViewController("/register").setViewName("forward:/index.html");
        registry.addViewController("/backend").setViewName("forward:/index.html");
        registry.addViewController("/backend/**").setViewName("forward:/index.html");
    }
}