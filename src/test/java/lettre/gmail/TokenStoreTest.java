package lettre.gmail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class TokenStoreTest {

    @TempDir
    Path temp;

    @Test
    void roundTripsTokens() {
        TokenStore store = new TokenStore(temp.resolve("lettre"));
        assertFalse(Files.exists(store.file()));

        TokenStore.Token token = new TokenStore.Token("access-1", "refresh-1", 1762630800000L,
                "https://www.googleapis.com/auth/gmail.readonly");
        store.save(token);
        assertEquals(token, store.load());

        store.save(new TokenStore.Token("access-2", "refresh-1", 1762630860000L, null));
        assertEquals(new TokenStore.Token("access-2", "refresh-1", 1762630860000L, null), store.load());
    }

    @Test
    void loadWithoutFileReturnsNull() {
        TokenStore store = new TokenStore(temp.resolve("lettre"));
        assertFalse(Files.exists(store.file()));
        assertNull(store.load());
    }

    @Test
    @EnabledOnOs(OS.LINUX)
    void tokenFileAndDirectoryAreOwnerOnly() throws IOException {
        TokenStore store = new TokenStore(temp.resolve("lettre"));
        store.save(new TokenStore.Token("access-1", "refresh-1", 1L, null));

        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(store.file())));
        assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(store.dir())));
    }
}
