package com.example.weborder.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Route-level authentication rules. Public routes: register/login and
 * read-only product/category browsing. Admin routes require the ADMIN role.
 */
@Configuration
public class SaTokenConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptor(handle -> {
            SaRouter.match("/api/**")
                    .notMatch("/api/auth/login", "/api/auth/register")
                    .notMatch("/api/products", "/api/products/**")
                    .notMatch("/api/categories")
                    .notMatch("/api/version")
                    .check(r -> StpUtil.checkLogin());
            SaRouter.match("/api/admin/**").check(r -> StpUtil.checkRole("ADMIN"));
        })).addPathPatterns("/api/**");
    }
}
