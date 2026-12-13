package lettre.gmail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import static org.assertj.core.api.Assertions.assertThat;

class TokenStoreTest {

    @TempDir
    Path temp;

    @Test
    void roundTripsTokens() {
        TokenStore store = new TokenStore(temp.resolve("lettre"));
        assertThat(store.file()).doesNotExist();

        TokenStore.Token token = new TokenStore.Token("access-1", "refresh-1", 1762630800000L,
                "https://www.googleapis.com/auth/gmail.readonly");
        store.save(token);
        assertThat(store.load()).isEqualTo(token);

        store.save(new TokenStore.Token("access-2", "refresh-1", 1762630860000L, null));
        assertThat(store.load()).isEqualTo(new TokenStore.Token("access-2", "refresh-1", 1762630860000L, null));
    }

    @Test
    void loadWithoutFileReturnsNull() {
        TokenStore store = new TokenStore(temp.resolve("lettre"));
        assertThat(store.file()).doesNotExist();
        assertThat(store.load()).isNull();
    }

    @Test
    @EnabledOnOs(OS.LINUX)
    void tokenFileAndDirectoryAreOwnerOnly() throws IOException {
        TokenStore store = new TokenStore(temp.resolve("lettre"));
        store.save(new TokenStore.Token("access-1", "refresh-1", 1L, null));

        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(store.file()))).isEqualTo("rw-------");
        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(store.dir()))).isEqualTo("rwx------");
    }
}
