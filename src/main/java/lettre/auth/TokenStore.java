package lettre.auth;

import java.io.IOException;
import java.io.Reader;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

/**
 * Token cache at ~/.lettre/gmail-token.json (or a given directory). The file is written with
 * 0600 permissions and the directory with 0700, so nothing but the owner reads the token.
 */
public final class TokenStore {

    public static final String TOKEN_FILE = "gmail-token.json";

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final Set<PosixFilePermission> FILE_0600 = PosixFilePermissions.fromString("rw-------");
    private static final Set<PosixFilePermission> DIR_0700 = PosixFilePermissions.fromString("rwx------");

    public record Token(String accessToken, String refreshToken, long expiresAtMs, String scope) {
    }

    private final Path dir;

    public TokenStore(Path dir) {
        this.dir = dir;
    }

    public static TokenStore inDefaultDir() {
        return new TokenStore(Path.of(System.getProperty("user.home"), ".lettre"));
    }

    public Path file() {
        return dir.resolve(TOKEN_FILE);
    }

    Path dir() {
        return dir;
    }

    /** Stored token or null when never authorized. */
    public Token load() {
        Path file = file();
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Token token = GSON.fromJson(reader, Token.class);
            return token == null || token.accessToken() == null || token.accessToken().isEmpty()
                    ? null
                    : token;
        } catch (IOException | RuntimeException e) {
            throw new AuthFailedException(
                    "cannot read token file " + file + " (delete it to force a fresh login): " + e.getMessage(), e);
        }
    }

    public void save(Token token) {
        try {
            if (!Files.isDirectory(dir)) {
                Files.createDirectories(dir);
                try {
                    Files.setPosixFilePermissions(dir, DIR_0700);
                } catch (UnsupportedOperationException ignored) {
                    // non-POSIX filesystem: directory permission restriction unavailable
                }
            }
            Path file = file();
            byte[] json = GSON.toJson(token).getBytes(StandardCharsets.UTF_8);
            writeOwnerOnly(file, json);
        } catch (IOException e) {
            throw new AuthFailedException("cannot write token file " + file() + ": " + e.getMessage(), e);
        }
    }

    /** Creates the file 0600 from the start, so the token is never world-readable at any point. */
    private static void writeOwnerOnly(Path file, byte[] json) throws IOException {
        Set<StandardOpenOption> options = Set.of(StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        try {
            write(file, json, options, PosixFilePermissions.asFileAttribute(FILE_0600));
        } catch (UnsupportedOperationException e) {
            // non-POSIX filesystem: default permissions are the platform's own ACLs
            write(file, json, options);
        }
    }

    private static void write(Path file, byte[] json, Set<StandardOpenOption> options,
            FileAttribute<?>... attributes) throws IOException {
        try (SeekableByteChannel channel = Files.newByteChannel(file, options, attributes)) {
            channel.write(ByteBuffer.wrap(json));
        }
    }
}
