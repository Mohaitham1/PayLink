package com.paylink.billers.infrastructure.http;

import com.paylink.billers.domain.exception.BillerUnavailableException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Small HTTP client shared by the adapters. Every problem becomes BillerUnavailableException. */
@Component
public class BillerHttpClient {

  /** Status code and body of a biller answer. */
  public record HttpResult(int status, String body) {}

  private final HttpClient client;
  private final Duration timeout;

  /** Creates the client with the biller timeout from configuration (10 seconds). */
  public BillerHttpClient(@Value("${paylink.billers.timeout-seconds}") long timeoutSeconds) {
    this.timeout = Duration.ofSeconds(timeoutSeconds);
    this.client =
        HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(timeout)
            .build();
  }

  /** Sends a GET request. */
  public HttpResult get(String url, Map<String, String> headers) {
    HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url)).GET();
    return send(builder, headers);
  }

  /** Sends a POST request with a text body. */
  public HttpResult post(
      String url, String contentType, String body, Map<String, String> headers) {
    HttpRequest.Builder builder =
        HttpRequest.newBuilder(URI.create(url))
            .header("Content-Type", contentType)
            .POST(HttpRequest.BodyPublishers.ofString(body));
    return send(builder, headers);
  }

  private HttpResult send(HttpRequest.Builder builder, Map<String, String> headers) {
    headers.forEach(builder::header);
    try {
      HttpResponse<String> response =
          client.send(builder.timeout(timeout).build(), HttpResponse.BodyHandlers.ofString());
      return new HttpResult(response.statusCode(), response.body());
    } catch (IOException exception) {
      throw new BillerUnavailableException("no answer within the timeout", exception);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new BillerUnavailableException("request interrupted", exception);
    }
  }
}