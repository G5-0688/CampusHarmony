package com.campusharmony.config;

import com.campusharmony.security.Access;
import com.campusharmony.security.Identity;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.*;

@Configuration
public class CorsConfig implements WebMvcConfigurer, HandlerInterceptor {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins("http://localhost:5173", "http://127.0.0.1:5173")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS")
                .allowedHeaders("Content-Type", "X-Campus-Request", "Accept")
                .allowCredentials(true);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        if (!method.getBeanType().getPackageName().startsWith("com.campusharmony")) {
            return true;
        }

        boolean reading = Set.of("GET", "HEAD", "OPTIONS").contains(request.getMethod());
        if (!reading && !"1".equals(request.getHeader("X-Campus-Request"))) {
            response.sendError(403);
            return false;
        }

        // A new endpoint is admin-only unless its method explicitly allows another role.
        Access access = method.getMethodAnnotation(Access.class);
        List<String> roles = access == null ? List.of("admin") : Arrays.asList(access.value());
        if (roles.contains("public")) {
            return true;
        }

        HttpSession session = request.getSession(false);
        Identity user = session == null ? null : (Identity) session.getAttribute("user");
        if (user == null) {
            response.sendError(401);
            return false;
        }
        if (!roles.contains(user.getRole())) {
            response.sendError(403);
            return false;
        }
        return true;
    }
}
