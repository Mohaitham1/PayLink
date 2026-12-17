package com.paylink.fraud.api.controller;

import com.paylink.fraud.api.dto.FraudDtos.AccountBlockRequest;
import com.paylink.fraud.api.dto.FraudDtos.AccountBlockResponse;
import com.paylink.fraud.api.dto.FraudDtos.AccountUnblockRequest;
import com.paylink.fraud.application.FraudAccountBlockService;
import com.paylink.shared.api.ApiSuccessResponse;
import com.paylink.shared.security.annotation.Authenticated;
import com.paylink.shared.security.annotation.AuthorizedRole;
import com.paylink.shared.security.enums.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Defines FraudController for the PayLink module.
 */
@RestController
@RequestMapping("/api/v1/fraud/accounts")
public class FraudController {
  private final FraudAccountBlockService accountBlocks;

  public FraudController(FraudAccountBlockService accountBlocks) {
    this.accountBlocks = accountBlocks;
  }

  /**
   * Executes the block operation.
   */
  @PostMapping("/{accountType}/{accountId}/block")
  @Authenticated
  @AuthorizedRole({Role.SUPPORT, Role.ADMIN})
  public ResponseEntity<ApiSuccessResponse<AccountBlockResponse>> block(
      @PathVariable String accountType,
      @PathVariable UUID accountId,
      @Valid @RequestBody AccountBlockRequest body,
      HttpServletRequest request) {
    String actor = request.getAttribute("userId") + "|" + request.getAttribute("role");
    AccountBlockResponse result = accountBlocks.block(accountType, accountId, body, actor);
    return ResponseEntity.ok(new ApiSuccessResponse<>("Account blocked", 200, result, null));
  }

  /**
   * Executes the unblock operation.
   */
  @PostMapping("/{accountType}/{accountId}/unblock")
  @Authenticated
  @AuthorizedRole({Role.SUPPORT, Role.ADMIN})
  public ResponseEntity<ApiSuccessResponse<Integer>> unblock(
      @PathVariable String accountType,
      @PathVariable UUID accountId,
      @Valid @RequestBody AccountUnblockRequest body,
      HttpServletRequest request) {
    String actor = request.getAttribute("userId") + "|" + request.getAttribute("role");
    int released = accountBlocks.unblock(accountType, accountId, body.reason(), actor);
    return ResponseEntity.ok(new ApiSuccessResponse<>("Account unblocked", 200, released, null));
  }
}
