package lettre.gmail;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

        assertThat(receiver.awaitCode(Duration.ofSeconds(5))).isEqualTo("real-code");
    }

    @Test
    void rejectsARedirectWithTheWrongState() throws Exception {
        request("code=attacker-code", "not-the-state-" + receiver.state());

        assertThatThrownBy(() -> receiver.awaitCode(Duration.ofSeconds(5)))
                .isExactlyInstanceOf(AuthFailedException.class)
                .hasMessage("authorization redirect rejected: state mismatch (not the request lettre started)");
    }

    @Test
    void rejectsARedirectWithoutAState() throws Exception {
        request("code=attacker-code", null);

        assertThatThrownBy(() -> receiver.awaitCode(Duration.ofSeconds(5)))
                .isExactlyInstanceOf(AuthFailedException.class)
                .hasMessage("authorization redirect rejected: state mismatch (not the request lettre started)");
    }

    @Test
    void reportsADeclinedConsent() throws Exception {
        request("error=access_denied", null);

        assertThatThrownBy(() -> receiver.awaitCode(Duration.ofSeconds(5)))
                .isInstanceOf(AuthFailedException.class)
                .hasMessage("authorization declined (access_denied)");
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
