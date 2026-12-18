package com.paylink.accounts.application.service;

import com.paylink.shared.security.enums.Role;
import com.paylink.shared.security.service.PasswordService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Authenticates configuration-provisioned {@link Role#SUPPORT} and {@link Role#ADMIN} accounts.
 *
 * <p>Staff accounts are disabled by default unless explicit non-blank credentials are provided via
 * application configuration or environment variables, preventing public registration or default
 * password exposure.
 */
@Component
public class PrivilegedAccountAuthProvider {

  private final Map<Role, ConfiguredAccount> accounts = new EnumMap<>(Role.class);
  private final PasswordService passwordService;

  /** Creates a provider with no configured privileged accounts. */
  public static PrivilegedAccountAuthProvider disabled() {
    return new PrivilegedAccountAuthProvider(null, "", "", "", "", "", "", "", "");
  }

  /** Creates a provider populated from application properties. */
  @Autowired
  public PrivilegedAccountAuthProvider(
      PasswordService passwordService,
      @Value("${paylink.auth.support.account-id:00000000-0000-0000-0000-000000000101}")
          String supportAccountId,
      @Value("${paylink.auth.support.username:}") String supportUsername,
      @Value("${paylink.auth.support.password-hash:}") String supportPasswordHash,
      @Value("${paylink.auth.support.password:}") String supportPassword,
      @Value("${paylink.auth.admin.account-id:00000000-0000-0000-0000-000000000102}")
          String adminAccountId,
      @Value("${paylink.auth.admin.username:}") String adminUsername,
      @Value("${paylink.auth.admin.password-hash:}") String adminPasswordHash,
      @Value("${paylink.auth.admin.password:}") String adminPassword) {
    this.passwordService = passwordService;
    registerIfConfigured(
        Role.SUPPORT, supportAccountId, supportUsername, supportPasswordHash, supportPassword);
    registerIfConfigured(
        Role.ADMIN, adminAccountId, adminUsername, adminPasswordHash, adminPassword);
  }

  /**
   * Verifies configured credentials for a privileged role and returns the configured account ID.
   *
   * @param role the privileged role ({@link Role#SUPPORT} or {@link Role#ADMIN})
   * @param identifier the supplied username/identifier
   * @param rawPassword the supplied raw password
   * @return the configured account UUID when credentials match
   */
  public Optional<UUID> authenticate(Role role, String identifier, String rawPassword) {
    if (role != Role.SUPPORT && role != Role.ADMIN) {
      return Optional.empty();
    }
    ConfiguredAccount account = accounts.get(role);
    if (account == null || identifier == null || rawPassword == null) {
      return Optional.empty();
    }
    String normalizedIdentifier = identifier.trim();
    if (!constantTimeEquals(account.username(), normalizedIdentifier)) {
      return Optional.empty();
    }
    if (account.passwordHash() != null && passwordService != null) {
      return passwordService.compare(rawPassword, account.passwordHash())
          ? Optional.of(account.accountId())
          : Optional.empty();
    }
    if (account.plainPassword() != null
        && constantTimeEquals(account.plainPassword(), rawPassword)) {
      return Optional.of(account.accountId());
    }
    return Optional.empty();
  }

  private void registerIfConfigured(
      Role role,
      String rawAccountId,
      String rawUsername,
      String rawPasswordHash,
      String rawPassword) {
    String username = trimToNull(rawUsername);
    String passwordHash = trimToNull(rawPasswordHash);
    String plainPassword = trimToNull(rawPassword);
    if (username == null || (passwordHash == null && plainPassword == null)) {
      return;
    }
    UUID accountId =
        rawAccountId == null || rawAccountId.isBlank()
            ? defaultAccountId(role)
            : UUID.fromString(rawAccountId.trim());
    accounts.put(role, new ConfiguredAccount(accountId, username, passwordHash, plainPassword));
  }

  private static UUID defaultAccountId(Role role) {
    return role == Role.SUPPORT
        ? UUID.fromString("00000000-0000-0000-0000-000000000101")
        : UUID.fromString("00000000-0000-0000-0000-000000000102");
  }

  private static String trimToNull(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  private static boolean constantTimeEquals(String expected, String actual) {
    return MessageDigest.isEqual(
        Objects.requireNonNullElse(expected, "").getBytes(StandardCharsets.UTF_8),
        Objects.requireNonNullElse(actual, "").getBytes(StandardCharsets.UTF_8));
  }

  private record ConfiguredAccount(
      UUID accountId, String username, String passwordHash, String plainPassword) {}
}
