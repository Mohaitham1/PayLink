package com.paylink.health;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Controller that exposes simple health and welcome endpoints. */
@RestController
public class HealthController {

  @GetMapping("/")
  public Map<String, String> home() {
    return Map.of("message", "PayLink API is running");
  }

  @GetMapping("/health")
  public Map<String, String> health() {
    return Map.of("status", "UP");
  }
}
