package com.hafij.screenlingo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class UpdateCheckTest {
    private static final String OWN = "https://github.com/Hafij-DEU/live-translate/releases/";
    private static final String APK = OWN + "download/v1.10.0/ScreenLingo-1.10.0.apk";
    private static final String SHA = "0123456789abcdef".repeat(4);
    private static final long DAY = 24 * 3600_000L;

    private static UpdateCheck.Release release(String... assets) throws IOException {
        Map<String, String> digests = new HashMap<>();
        for (String asset : assets) digests.put(asset, "sha256:" + SHA.toUpperCase(Locale.ROOT));
        return release(digests);
    }

    private static UpdateCheck.Release release(Map<String, String> assets) throws IOException {
        return new UpdateCheck.Release("v1.10.0", false, "## Changes\r\n- **New:** a `thing`\r\ntext\n* two", assets);
    }

    @Test
    public void versionsAreComparedAsNumbers() {
        assertTrue(UpdateCheck.newer("1.10.0", "1.9.9"));
        assertTrue(UpdateCheck.newer("v2.0.0", "1.99.99"));
        assertFalse(UpdateCheck.newer("1.10.0", "1.10.0"));
        assertFalse(UpdateCheck.newer("1.9.0", "1.10.0"));
        assertFalse(UpdateCheck.newer("", "1.0.0"));
        assertTrue(UpdateCheck.newer("1.2.0", "1.2.0-beta.1"));
        assertFalse(UpdateCheck.newer("1.2.0-beta.1", "1.2.0"));
    }

    @Test
    public void onlyThisAppsOwnApkIsTaken() throws IOException {
        assertEquals(APK, release(OWN + "download/v1.10.0/SHA256SUMS", APK).url);
        assertEquals(SHA, release(APK).sha256);
        for (String digest : new String[]{"", "sha256:12", "sha512:" + SHA}) {
            UpdateCheck.Release r = release(Collections.singletonMap(APK, digest));
            assertNull("without a hash nothing is installed", r.sha256);
            assertEquals(OWN + "tag/v1.10.0", r.url);
        }
        for (String other : new String[]{
                "https://example.com/ScreenLingo-1.10.0.apk",
                "https://github.com/Other/live-translate/releases/download/v1.10.0/ScreenLingo-1.10.0.apk",
                OWN + "download/v1.10.0/other.apk"}) {
            UpdateCheck.Release r = release(other);
            assertNull(r.sha256);
            assertEquals(OWN + "tag/v1.10.0", r.url);
        }
    }

    @Test
    public void notesAreTheBulletLines() throws IOException {
        assertEquals(Arrays.asList("New: a thing", "two"), release().notes);
        String many = String.join("\n", Collections.nCopies(20, "- line"));
        assertEquals(8, new UpdateCheck.Release("v1.0.0", false, many, Collections.emptyMap()).notes.size());
    }

    @Test
    public void unfinishedReleasesAndStrangeTagsAreRefused() {
        assertThrows(IOException.class, () -> new UpdateCheck.Release("v2.0.0", true, "", Collections.emptyMap()));
        for (String tag : new String[]{"", "nightly", "v1/../.."}) {
            assertThrows(IOException.class, () -> new UpdateCheck.Release(tag, false, "", Collections.emptyMap()));
        }
    }

    @Test
    public void looksOnceADayAndRespectsSkip() {
        long now = 1_000 * DAY;
        assertTrue(UpdateCheck.due(now, 0));
        assertFalse(UpdateCheck.due(now, now - DAY + 1));
        assertTrue(UpdateCheck.due(now, now - DAY));
        assertTrue("the clock was set back", UpdateCheck.due(now, now + DAY));
        assertTrue(UpdateCheck.offered("1.10.0", "1.9.0", "", false));
        assertFalse(UpdateCheck.offered("1.10.0", "1.9.0", "1.10.0", false));
        assertTrue(UpdateCheck.offered("1.10.0", "1.9.0", "1.10.0", true));
        assertTrue(UpdateCheck.offered("1.11.0", "1.9.0", "1.10.0", false));
        assertFalse(UpdateCheck.offered("1.9.0", "1.9.0", "", true));
    }

    @Test
    public void gitHubAnswersWhenTheServerDoesNot() throws Exception {
        List<String> asked = new ArrayList<>();
        UpdateCheck.Release r = UpdateCheck.firstAnswer(server -> {
            asked.add(server);
            if (server.contains("workers.dev")) throw new IOException("down");
            return release(APK);
        });
        assertEquals("1.10.0", r.version);
        assertEquals(Arrays.asList("https://app-counter.hafijbd.workers.dev/v1/github", "https://api.github.com"), asked);
        assertThrows(IOException.class, () -> UpdateCheck.firstAnswer(server -> {
            throw new IOException("offline");
        }));
    }
}
