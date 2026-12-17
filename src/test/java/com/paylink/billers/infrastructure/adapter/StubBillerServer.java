package com.paylink.billers.infrastructure.adapter;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/** Tiny HTTP server that plays a biller in adapter tests. */
final class StubBillerServer {

  private final HttpServer server;
  private volatile String lastRequestBody = "";
  private volatile String lastSignature;

  StubBillerServer() throws IOException {
    server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    server.start();
  }

  void on(String path, int status, String body) {
    on(path, status, body, 0);
  }

  void on(String path, int status, String body, long delayMillis) {
    server.createContext(
        path,
        exchange -> {
          lastRequestBody =
              new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
          lastSignature = exchange.getRequestHeaders().getFirst("X-Signature");
          try {
            Thread.sleep(delayMillis);
          } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
          }
          byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
          exchange.sendResponseHeaders(status, bytes.length);
          try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
          }
        });
  }

  String baseUrl() {
    return "http://localhost:" + server.getAddress().getPort();
  }

  String lastRequestBody() {
    return lastRequestBody;
  }

  String lastSignature() {
    return lastSignature;
  }

  void stop() {
    server.stop(0);
  }
}