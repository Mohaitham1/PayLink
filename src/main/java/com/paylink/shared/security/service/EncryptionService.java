package com.paylink.shared.security.service;

import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Encrypts and decrypts sensitive values with AES-GCM. */
@Service
public class EncryptionService {

  private static final String ALGORITHM = "AES/GCM/NoPadding";
  private static final int IV_LENGTH = 12;
  private static final int TAG_LENGTH = 128;

  private final SecretKeySpec secretKey;
  private final SecureRandom secureRandom = new SecureRandom();

  /**
   * Creates the service from a Base64 encoded 256-bit key.
   *
   * @param encodedKey the Base64 encoded encryption key
   * @throws IllegalArgumentException if the decoded key is not 32 bytes long
   */
  public EncryptionService(@Value("${app.security.encryption-key}") String encodedKey) {

    byte[] key = Base64.getDecoder().decode(encodedKey);

    if (key.length != 32) {
      throw new IllegalArgumentException("Encryption key must be 32 bytes");
    }

    this.secretKey = new SecretKeySpec(key, "AES");
  }

  /**
   * Encrypts a value using a random IV.
   *
   * @param plaintext the value to encrypt
   * @return the versioned, Base64 encoded ciphertext
   * @throws IllegalStateException if encryption fails
   */
  public String encrypt(String plaintext) {
    try {
      byte[] iv = new byte[IV_LENGTH];
      secureRandom.nextBytes(iv);

      Cipher cipher = Cipher.getInstance(ALGORITHM);

      cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(TAG_LENGTH, iv));

      byte[] encrypted =
          cipher.doFinal(plaintext.getBytes(java.nio.charset.StandardCharsets.UTF_8));

      ByteBuffer buffer = ByteBuffer.allocate(iv.length + encrypted.length);

      buffer.put(iv);
      buffer.put(encrypted);

      return "v1:" + Base64.getEncoder().encodeToString(buffer.array());

    } catch (Exception e) {
      throw new IllegalStateException("Encryption failed", e);
    }
  }

  /**
   * Decrypts a value that was produced by {@link #encrypt(String)}.
   *
   * @param encryptedData the versioned, Base64 encoded ciphertext
   * @return the original plaintext
   * @throws IllegalStateException if decryption fails
   */
  public String decrypt(String encryptedData) {
    try {
      if (!encryptedData.startsWith("v1:")) {
        throw new IllegalArgumentException("Unsupported encrypted data format");
      }

      byte[] data = Base64.getDecoder().decode(encryptedData.substring(3));

      if (data.length <= IV_LENGTH) {
        throw new IllegalArgumentException("Invalid encrypted data");
      }

      ByteBuffer buffer = ByteBuffer.wrap(data);

      byte[] iv = new byte[IV_LENGTH];
      buffer.get(iv);

      byte[] encrypted = new byte[buffer.remaining()];
      buffer.get(encrypted);

      Cipher cipher = Cipher.getInstance(ALGORITHM);

      cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(TAG_LENGTH, iv));

      byte[] decrypted = cipher.doFinal(encrypted);

      return new String(decrypted, java.nio.charset.StandardCharsets.UTF_8);

    } catch (Exception e) {
      throw new IllegalStateException("Decryption failed", e);
    }
  }
}
