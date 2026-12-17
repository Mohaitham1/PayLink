package com.paylink.billers.infrastructure.adapter;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Signs ElectroCo v2 requests: HMAC-SHA256 over "METHOD\nPATH_AND_QUERY\nBODY", hex encoded. */
@Component
public class ElectroCoRequestSigner {

  private final byte[] secret;

  /** Creates the signer. The secret comes from configuration. */
  public ElectroCoRequestSigner(
      @Value("${paylink.billers.electroco.signing-secret}") String secret) {
    this.secret = secret.getBytes(StandardCharsets.UTF_8);
  }

  /** Returns the signature for the X-Signature header. */
  public String sign(String method, String pathAndQuery, String body) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(secret, "HmacSHA256"));
      String canonical = method + "\n" + pathAndQuery + "\n" + body;
      return HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException | InvalidKeyException exception) {
      throw new IllegalStateException("Cannot sign ElectroCo request", exception);
    }
  }
}