package lettre.auth;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.List;

import com.google.api.client.auth.oauth2.BearerToken;
import com.google.api.client.auth.oauth2.ClientParametersAuthentication;
import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeRequestUrl;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeTokenRequest;
import com.google.api.client.googleapis.auth.oauth2.GoogleTokenResponse;
import com.google.api.client.http.GenericUrl;
import com.google.api.client.http.HttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.gmail.Gmail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import lettre.gmail.GmailClient;
import lettre.gmail.GoogleGmailClient;

/**
 * OAuth installed-app flow, scope gmail.readonly only. Reuses the cached token from
 * ~/.lettre/ and refreshes it in place; performs the browser consent dance on first run.
 */
public final class Auth {

    private static final Logger logger = LoggerFactory.getLogger(Auth.class);

    public static final String GMAIL_READONLY_SCOPE = "https://www.googleapis.com/auth/gmail.readonly";
    private static final String TOKEN_SERVER = "https://oauth2.googleapis.com/token";
    private static final Duration CODE_TIMEOUT = Duration.ofMinutes(5);
    private static final long EXPIRY_SAFETY_MARGIN_MS = 60_000L;

    private final HttpTransport transport = new NetHttpTransport();
    private final JsonFactory jsonFactory = GsonFactory.getDefaultInstance();

    public GmailClient openGmailClient(ClientSecret secret) {
        TokenStore store = TokenStore.inDefaultDir();
        Credential credential = credential(secret, store);
        Gmail gmail = new Gmail.Builder(transport, jsonFactory, credential)
                .setApplicationName("lettre")
                .build();
        return new GoogleGmailClient(gmail);
    }

    private Credential credential(ClientSecret secret, TokenStore store) {
        TokenStore.Token stored = store.load();
        if (stored == null) {
            return firstLogin(secret, store);
        }
        Credential credential = buildCredential(secret, stored);
        if (stored.expiresAtMs() - System.currentTimeMillis() < EXPIRY_SAFETY_MARGIN_MS) {
            if (stored.refreshToken() == null) {
                throw new AuthFailedException(
                        "cached access token expired and no refresh token was stored.\n"
                        + "Delete " + store.file() + " and rerun to consent again.");
            }
            try {
                credential.refreshToken();
            } catch (IOException e) {
                throw new AuthFailedException(
                        "Google rejected the cached token (revoked?): "
                        + firstLine(e.getMessage()) + "\n"
                        + "Delete " + store.file() + " and rerun to consent again.", e);
            }
            store.save(new TokenStore.Token(credential.getAccessToken(),
                    stored.refreshToken(),
                    credential.getExpirationTimeMilliseconds(),
                    stored.scope()));
        }
        return credential;
    }

    private Credential firstLogin(ClientSecret secret, TokenStore store) {
        try (LoopbackReceiver receiver = new LoopbackReceiver()) {
            String redirectUri = receiver.redirectUri();
            GoogleAuthorizationCodeRequestUrl request =
                    new GoogleAuthorizationCodeRequestUrl(secret.clientId(), redirectUri,
                            List.of(GMAIL_READONLY_SCOPE)).setAccessType("offline");
            request.put("prompt", "consent");
            request.put("state", receiver.state());
            String consentUrl = request.build();

            System.out.println("No cached token: opening the browser for Google consent.");
            System.out.println("If the browser does not open, visit: " + consentUrl);
            openBrowser(URI.create(consentUrl));

            String code = receiver.awaitCode(CODE_TIMEOUT);
            GoogleTokenResponse response = new GoogleAuthorizationCodeTokenRequest(
                    transport, jsonFactory, secret.clientId(), secret.clientSecret(), code, redirectUri)
                    .execute();
            long expiresAt = System.currentTimeMillis()
                    + (response.getExpiresInSeconds() == null ? 3600 : response.getExpiresInSeconds()) * 1000L;
            TokenStore.Token token = new TokenStore.Token(response.getAccessToken(),
                    response.getRefreshToken(), expiresAt, response.getScope());
            store.save(token);
            return buildCredential(secret, token);
        } catch (IOException e) {
            throw new AuthFailedException("OAuth consent flow failed: " + firstLine(e.getMessage()), e);
        }
    }

    private Credential buildCredential(ClientSecret secret, TokenStore.Token token) {
        Credential credential = new Credential.Builder(BearerToken.authorizationHeaderAccessMethod())
                .setTransport(transport)
                .setJsonFactory(jsonFactory)
                .setTokenServerUrl(new GenericUrl(TOKEN_SERVER))
                .setClientAuthentication(new ClientParametersAuthentication(secret.clientId(), secret.clientSecret()))
                .build();
        credential.setAccessToken(token.accessToken());
        if (token.refreshToken() != null) {
            credential.setRefreshToken(token.refreshToken());
        }
        if (token.expiresAtMs() > 0) {
            credential.setExpirationTimeMilliseconds(token.expiresAtMs());
        }
        return credential;
    }

    private static void openBrowser(URI uri) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(uri);
            }
        } catch (IOException | RuntimeException e) {
            logger.warn("Could not open a browser: {}", firstLine(e.getMessage()));
        }
    }

    private static String firstLine(String message) {
        return message == null ? "unknown error" : message.split("\n", 2)[0];
    }
}
