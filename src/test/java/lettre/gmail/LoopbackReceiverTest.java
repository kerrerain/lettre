package lettre.gmail;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

class LoopbackReceiverTest {

    private LoopbackReceiver receiver;
    private final HttpClient client = HttpClient.newHttpClient();

    @BeforeEach
    void start() throws Exception {
        receiver = new LoopbackReceiver();
    }

    @AfterEach
    void stop() {
        receiver.close();
    }

    @Test
    void returnsTheCodeWhenTheStateMatches() throws Exception {
        request("code=real-code", receiver.state());

        assertEquals("real-code", receiver.awaitCode(Duration.ofSeconds(5)));
    }

    @Test
    void rejectsARedirectWithTheWrongState() throws Exception {
        request("code=attacker-code", "not-the-state-" + receiver.state());

        AuthFailedException e = assertThrowsExactly(AuthFailedException.class,
                () -> receiver.awaitCode(Duration.ofSeconds(5)));
        assertEquals("authorization redirect rejected: state mismatch (not the request lettre started)",
                e.getMessage());
    }

    @Test
    void rejectsARedirectWithoutAState() throws Exception {
        request("code=attacker-code", null);

        AuthFailedException e = assertThrowsExactly(AuthFailedException.class,
                () -> receiver.awaitCode(Duration.ofSeconds(5)));
        assertEquals("authorization redirect rejected: state mismatch (not the request lettre started)",
                e.getMessage());
    }

    @Test
    void reportsADeclinedConsent() throws Exception {
        request("error=access_denied", null);

        AuthFailedException e = assertThrows(AuthFailedException.class,
                () -> receiver.awaitCode(Duration.ofSeconds(5)));
        assertEquals("authorization declined (access_denied)", e.getMessage());
    }

    private void request(String query, String state) throws Exception {
        String uri = receiver.redirectUri() + "?" + query;
        if (state != null) {
            uri += "&state=" + state;
        }
        client.send(HttpRequest.newBuilder(URI.create(uri)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
