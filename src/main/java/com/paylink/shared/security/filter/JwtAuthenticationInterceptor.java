package com.paylink.shared.security.filter;

import com.paylink.shared.api.ApiErrorResponse;
import com.paylink.shared.security.annotation.Authenticated;
import com.paylink.shared.security.annotation.AuthorizedRole;
import com.paylink.shared.security.enums.Role;
import com.paylink.shared.security.service.TokenService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.util.Arrays;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import tools.jackson.databind.json.JsonMapper;

/** Interceptor that validates JWT access tokens and enforces role based access. */
@Component
public class JwtAuthenticationInterceptor implements HandlerInterceptor {

  private final TokenService tokenService;
  private final JsonMapper jsonMapper;

  public JwtAuthenticationInterceptor(TokenService tokenService, JsonMapper jsonMapper) {
    this.tokenService = tokenService;
    this.jsonMapper = jsonMapper;
  }

  @Override
  public boolean preHandle(
      HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
    if (!(handler instanceof HandlerMethod handlerMethod)) {
      return true;
    }

    AuthorizedRole authorizedRole =
        AnnotatedElementUtils.findMergedAnnotation(
            handlerMethod.getMethod(), AuthorizedRole.class);

    if (authorizedRole == null) {
      authorizedRole =
          AnnotatedElementUtils.findMergedAnnotation(
              handlerMethod.getBeanType(), AuthorizedRole.class);
    }

    boolean requiresAuthentication =
        authorizedRole != null
            || AnnotatedElementUtils.hasAnnotation(
                handlerMethod.getMethod(), Authenticated.class)
            || AnnotatedElementUtils.hasAnnotation(
                handlerMethod.getBeanType(), Authenticated.class);

    if (!requiresAuthentication) {
      return true;
    }

    String authorization = request.getHeader("Authorization");

    if (authorization == null || !authorization.startsWith("Bearer ")) {
      writeError(
          response, request, HttpStatus.UNAUTHORIZED, "A valid access token is required");
      return false;
    }

    try {
      String token = authorization.substring(7);
      Claims claims = tokenService.verifyToken(token);

      if (!"ACCESS".equals(claims.get("type", String.class))) {
        writeError(
            response, request, HttpStatus.UNAUTHORIZED, "A valid access token is required");
        return false;
      }

      String userId = claims.getSubject();
      String roleName = claims.get("role", String.class);
      Role userRole = Role.valueOf(roleName);

      request.setAttribute("userId", userId);
      request.setAttribute("role", roleName);

      if (authorizedRole != null && !Arrays.asList(authorizedRole.value()).contains(userRole)) {
        writeError(
            response,
            request,
            HttpStatus.FORBIDDEN,
            "You are not allowed to access this resource");
        return false;
      }

      return true;

    } catch (Exception exception) {
      writeError(
          response, request, HttpStatus.UNAUTHORIZED, "A valid access token is required");
      return false;
    }
  }

  private void writeError(
      HttpServletResponse response,
      HttpServletRequest request,
      HttpStatus status,
      String message)
      throws Exception {
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    jsonMapper.writeValue(
        response.getWriter(),
        new ApiErrorResponse(
            Instant.now(),
            status.value(),
            status.getReasonPhrase(),
            message,
            request.getRequestURI()));
  }
}
