package lettre.gmail;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.sun.net.httpserver.HttpServer;

/**
 * Minimal OAuth loopback receiver: binds an ephemeral port on 127.0.0.1 and waits for Google
 * to redirect back with the authorization code. Built on the JDK http server, no extra deps.
 *
 * Generates its own random OAuth state at construction; a redirect whose state does not
 * match is rejected, so no other local process or page can inject an authorization code.
 */
final class LoopbackReceiver implements AutoCloseable {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final HttpServer server;
    private final int port;
    private final String state;
    private final CompletableFuture<String> code = new CompletableFuture<>();

    LoopbackReceiver() throws IOException {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        port = server.getAddress().getPort();
        server.createContext("/", exchange -> {
            String query = exchange.getRequestURI().getRawQuery();
            String code = query == null ? null : queryParam(query, "code");
            String error = query == null ? null : queryParam(query, "error");
            String state = query == null ? null : queryParam(query, "state");
            if (code == null) {
                this.code.completeExceptionally(new AuthFailedException(
                        "authorization declined" + (error == null ? "" : " (" + error + ")")));
            } else if (!this.state.equals(state)) {
                this.code.completeExceptionally(new AuthFailedException(
                        "authorization redirect rejected: state mismatch (not the request lettre started)"));
            } else {
                this.code.complete(code);
            }
            byte[] page = "<html><body><p>lettre: authorization received. You can close this tab.</p></body></html>"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            exchange.sendResponseHeaders(200, page.length);
            try (OutputStream body = exchange.getResponseBody()) {
                body.write(page);
            }
        });
        server.start();
    }

    String redirectUri() {
        return "http://127.0.0.1:" + port + "/";
    }

    /** The OAuth state this receiver expects in the callback; put it in the consent URL. */
    String state() {
        return state;
    }

    String awaitCode(Duration timeout) {
        try {
            return code.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            throw new AuthFailedException("no authorization code received within " + timeout.toMinutes() + " minutes");
        } catch (Exception e) {
            if (e.getCause() instanceof AuthFailedException authFailed) {
                throw authFailed;
            }
            throw new AuthFailedException("authorization failed: " + e.getMessage(), e);
        }
    }

    private static String queryParam(String query, String name) {
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2 && kv[0].equals(name)) {
                return URLDecoder.decode(kv[1], StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
