package com.paylink.shared.security.service;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/** Hashes and verifies passwords with BCrypt. */
@Service
public class PasswordService {

  private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);

  public String hash(String plaintext) {
    return encoder.encode(plaintext);
  }

  public boolean compare(String plaintext, String hashedPassword) {
    return encoder.matches(plaintext, hashedPassword);
  }
}
