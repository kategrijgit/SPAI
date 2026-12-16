package com.smartplan.backend.desktop;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DesktopLauncherTest {
    @TempDir
    Path home;

    @Test
    void desktopModeOnlyWithoutJwtSecretOrWithFlag() {
        assertTrue(DesktopLauncher.isDesktopLaunch(new String[]{"--desktop"}));
        assertFalse(DesktopLauncher.isDesktopLaunch(new String[]{"--jwt.secret=abc"}));
    }

    @Test
    void secretIsCreatedOnceAndReused() throws Exception {
        Path file = home.resolve("jwt-secret");
        String first = DesktopLauncher.loadOrCreateSecret(file);
        String second = DesktopLauncher.loadOrCreateSecret(file);

        assertEquals(first, second);
        assertEquals(32, Base64.getDecoder().decode(first).length);
        assertTrue(Files.isRegularFile(file));
    }

    @Test
    void h2DatabaseLivesInDataFolderWithForwardSlashes() {
        String url = DesktopLauncher.h2Url(home);
        assertTrue(url.startsWith("jdbc:h2:file:"));
        assertTrue(url.contains("/data/smartplan"));
        assertFalse(url.contains("\\"));
    }

    @Test
    void busyPortIsReplacedWithFreeOne() throws Exception {
        try (ServerSocket taken = new ServerSocket(0, 0, InetAddress.getByName("127.0.0.1"))) {
            int busy = taken.getLocalPort();
            int chosen = DesktopLauncher.choosePort(busy);
            assertNotEquals(busy, chosen);
            assertTrue(chosen > 0);
        }
    }

    @Test
    void staleOrMissingPortFileMeansNoRunningInstance() throws Exception {
        assertNull(DesktopLauncher.runningInstancePort(home));
        Files.writeString(home.resolve("port"), "1"); // nic tam nie działa
        assertNull(DesktopLauncher.runningInstancePort(home));
    }
}
