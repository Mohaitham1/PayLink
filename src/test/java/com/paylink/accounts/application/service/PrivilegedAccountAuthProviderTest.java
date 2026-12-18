package com.paylink.accounts.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.shared.security.enums.Role;
import com.paylink.shared.security.service.PasswordService;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PrivilegedAccountAuthProviderTest {

  private final PasswordService passwordService = new PasswordService();

  @Test
  void rejectsPrivilegedLoginWhenDisabledOrUnconfigured() {
    PrivilegedAccountAuthProvider provider = PrivilegedAccountAuthProvider.disabled();

    assertThat(provider.authenticate(Role.SUPPORT, "support@paylink.local", "secret"))
        .isEmpty();
    assertThat(provider.authenticate(Role.ADMIN, "admin@paylink.local", "secret")).isEmpty();
  }

  @Test
  void authenticatesConfiguredSupportAndAdminWithHashOrPlaintextAndRejectsCustomerRole() {
    String supportId = "11111111-1111-1111-1111-111111111111";
    String adminId = "22222222-2222-2222-2222-222222222222";
    String adminHash = passwordService.hash("AdminSecret#2026");

    PrivilegedAccountAuthProvider provider =
        new PrivilegedAccountAuthProvider(
            passwordService,
            supportId,
            "support.ops",
            "",
            "SupportSecret#2026",
            adminId,
            "admin.ops",
            adminHash,
            "");

    assertThat(provider.authenticate(Role.SUPPORT, " support.ops ", "SupportSecret#2026"))
        .contains(UUID.fromString(supportId));
    assertThat(provider.authenticate(Role.ADMIN, "admin.ops", "AdminSecret#2026"))
        .contains(UUID.fromString(adminId));
    assertThat(provider.authenticate(Role.ADMIN, "admin.ops", "wrong")).isEmpty();
    assertThat(provider.authenticate(Role.SUPPORT, "admin.ops", "SupportSecret#2026")).isEmpty();
    assertThat(provider.authenticate(Role.CUSTOMER, "support.ops", "SupportSecret#2026"))
        .isEmpty();
  }
}
