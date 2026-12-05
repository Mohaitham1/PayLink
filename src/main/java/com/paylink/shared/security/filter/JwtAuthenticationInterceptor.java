
package com.paylink.shared.security.filter;

import com.paylink.shared.security.annotation.Authenticated;
import com.paylink.shared.security.annotation.AuthorizedRole;
import com.paylink.shared.security.enums.Role;
import com.paylink.shared.security.service.TokenService;

import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

@Component
public class JwtAuthenticationInterceptor implements HandlerInterceptor {

    private final TokenService tokenService;

    public JwtAuthenticationInterceptor(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler
    ) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        AuthorizedRole authorizedRole =
                AnnotatedElementUtils.findMergedAnnotation(
                        handlerMethod.getMethod(),
                        AuthorizedRole.class
                );

        if (authorizedRole == null) {
            authorizedRole =
                    AnnotatedElementUtils.findMergedAnnotation(
                            handlerMethod.getBeanType(),
                            AuthorizedRole.class
                    );
        }

        boolean requiresAuthentication =
                authorizedRole != null ||
                AnnotatedElementUtils.hasAnnotation(
                        handlerMethod.getMethod(),
                        Authenticated.class
                ) ||
                AnnotatedElementUtils.hasAnnotation(
                        handlerMethod.getBeanType(),
                        Authenticated.class
                );

        if (!requiresAuthentication) {
            return true;
        }

        String authorization = request.getHeader("Authorization");

        if (authorization == null || !authorization.startsWith("Bearer ")) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return false;
        }

        try {
            String token = authorization.substring(7);
            Claims claims = tokenService.verifyToken(token);

            if (!"ACCESS".equals(claims.get("type", String.class))) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                return false;
            }

            String userId = claims.getSubject();
            String roleName = claims.get("role", String.class);

            Role userRole = Role.valueOf(roleName);

            request.setAttribute("userId", userId);
            request.setAttribute("role", roleName);

            if (authorizedRole != null &&
                    !Arrays.asList(authorizedRole.value()).contains(userRole)) {

                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                return false;
            }

            return true;

        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return false;
        }
    }
}
