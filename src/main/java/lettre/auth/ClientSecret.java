package lettre.auth;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * OAuth client application credentials (the client_secret.json downloaded from Google Cloud).
 * Resolution order: explicit path, LETTRE_CLIENT_SECRET env var, then ~/.lettre/client_secret.json.
 */
public record ClientSecret(String clientId, String clientSecret) {

    public static ClientSecret load(Path path) {
        if (path == null || !Files.isRegularFile(path)) {
            throw new AuthFailedException(missingSecretMessage(path));
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonObject credentials = root.has("installed") ? root.getAsJsonObject("installed")
                    : root.has("web") ? root.getAsJsonObject("web")
                    : null;
            if (credentials == null) {
                throw new AuthFailedException(
                        path + " has neither an \"installed\" nor a \"web\" section: " +
                        "download the OAuth client file again (application type: Desktop app)");
            }
            return new ClientSecret(credentials.get("client_id").getAsString(),
                    credentials.get("client_secret").getAsString());
        } catch (AuthFailedException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new AuthFailedException("cannot read OAuth client secret from " + path + ": " + e.getMessage(), e);
        }
    }

    private static String missingSecretMessage(Path path) {
        return "OAuth client secret not found. Tried: " + (path == null ? "(none)" : path) + ".\n"
                + "Download client_secret.json from Google Cloud Console (OAuth client, type Desktop),\n"
                + "then either pass --client-secret <path>, set LETTRE_CLIENT_SECRET=<path>,\n"
                + "or copy it to ~/.lettre/client_secret.json";
    }
}
