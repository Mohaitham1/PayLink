package com.paylink.shared.security.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Creates and verifies signed JWT access and refresh tokens. */
@Service
public class TokenService {

  private final SecretKey secretKey;
  private final long accessExpiration;
  private final long refreshExpiration;

  /**
   * Creates the service from the JWT configuration.
   *
   * @param secret the secret used to sign tokens
   * @param accessExpiration the access token lifetime in milliseconds
   * @param refreshExpiration the refresh token lifetime in milliseconds
   */
  public TokenService(
      @Value("${app.jwt.secret}") String secret,
      @Value("${app.jwt.access-expiration}") long accessExpiration,
      @Value("${app.jwt.refresh-expiration}") long refreshExpiration) {
    this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));

    this.accessExpiration = accessExpiration;
    this.refreshExpiration = refreshExpiration;
  }

  public String generateAccessToken(String userId, String role) {
    return generateToken(userId, role, accessExpiration, "ACCESS");
  }

  public String generateRefreshToken(String userId, String role) {
    return generateToken(userId, role, refreshExpiration, "REFRESH");
  }

  private String generateToken(String userId, String role, long expiration, String type) {
    Date now = new Date();

    return Jwts.builder()
        .subject(userId)
        .claim("role", role)
        .claim("type", type)
        .issuedAt(now)
        .expiration(new Date(now.getTime() + expiration))
        .signWith(secretKey)
        .compact();
  }

  /**
   * Verifies the signature of a token and returns its claims.
   *
   * @param token the signed JWT
   * @return the claims contained in the token
   */
  public Claims verifyToken(String token) {
    return Jwts.parser().verifyWith(secretKey).build().parseSignedClaims(token).getPayload();
  }
}
