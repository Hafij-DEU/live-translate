package com.hafij.screenlingo;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.IOException;
import java.io.InputStream;
import java.util.Scanner;
import java.util.concurrent.TimeUnit;

/** The release list that ships with the app (res/raw/changelog.json, newest first) and when to show it. */
final class WhatsNew {
    static final int SHOWN_RELEASES = 4;
    private static final long NEW_TAG_MS = TimeUnit.DAYS.toMillis(3);
    private static final String LAST_SEEN = "last_seen_version";
    private static final String SINCE = "last_seen_since";

    private WhatsNew() {}

    static String version(Context c) {
        PackageInfo info = info(c);
        return info == null || info.versionName == null ? "" : info.versionName;
    }

    /**
     * True once, on the first start after an update. Stores the version, and the time from which the NEW tags
     * are counted. A brand-new install only stores them. Call this before the screen saves any setting:
     * versions before 0.4.0 stored no version, so their saved settings show that this is an update.
     */
    static boolean isFirstStartAfterUpdate(Context c) {
        SharedPreferences store = Prefs.store(c);
        String version = version(c);
        String last = store.getString(LAST_SEEN, null);
        if (version.isEmpty() || version.equals(last)) return false;
        PackageInfo info = info(c);
        boolean updated = !store.getAll().isEmpty()
                || (info != null && info.lastUpdateTime != info.firstInstallTime);
        store.edit().putString(LAST_SEEN, version).putLong(SINCE, System.currentTimeMillis()).apply();
        return updated;
    }

    /** The latest release has red NEW tags for three days after its first start. */
    static boolean showNewTags(Context c) {
        long age = System.currentTimeMillis() - Prefs.store(c).getLong(SINCE, 0);
        return age >= 0 && age < NEW_TAG_MS;
    }

    static JSONArray changelog(Context c) throws IOException, JSONException {
        try (InputStream in = c.getResources().openRawResource(R.raw.changelog);
             Scanner all = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
            return new JSONArray(all.next());
        }
    }

    private static PackageInfo info(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
        } catch (Exception e) {
            return null;
        }
    }
}
