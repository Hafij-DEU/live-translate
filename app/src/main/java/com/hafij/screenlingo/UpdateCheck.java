package com.hafij.screenlingo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Looks for a newer version once a day and offers it in a pop-up. The developer's server is asked first: it
 * asks GitHub with its own key, so GitHub's limit of 60 checks an hour does not apply. GitHub itself is the
 * fallback. Update downloads and installs exactly the release shown (see {@link UpdateInstall}).
 * The "Check for new versions" setting turns the daily look off.
 */
final class UpdateCheck {
    private static final String REPO = "Hafij-DEU/live-translate";
    private static final String PAGE = "https://github.com/" + REPO + "/releases/";
    static final String[] SOURCES = {
            "https://app-counter.hafijbd.workers.dev/v1/github", "https://api.github.com"};
    private static final Pattern VERSION = Pattern.compile("v?(\\d{1,9})\\.(\\d{1,9})\\.(\\d{1,9})(-[\\w.-]+)?");
    private static final Pattern BULLET = Pattern.compile("\\s*[-*] (.+)");
    private static final long DAY = TimeUnit.DAYS.toMillis(1);
    private static final long FIRST_LOOK = 4_000;
    private static final int MAX_NOTES = 8;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    // Used on the main thread only.
    private static boolean running;
    /** Found by the daily look and not answered yet; it survives a rotation and waits for the home screen. */
    private static Release pending;
    /** The home screen while it is in front. */
    private static Runnable onPending;

    private UpdateCheck() {}

    /** The parts of a GitHub release the pop-up needs. */
    static final class Release {
        final String version;
        final List<String> notes;
        /** The APK, or the release page when there is no APK that can be checked. */
        final String url;
        /** The APK's hash from GitHub; null when url is the release page. */
        final String sha256;

        /** Throws when the answer is not a finished release. */
        Release(String tag, boolean unfinished, String body, Map<String, String> assets) throws IOException {
            if (unfinished || !VERSION.matcher(tag).matches()) throw new IOException("the answer is not a release");
            version = tag.startsWith("v") ? tag.substring(1) : tag;
            // Only this app's own release page: any other address in the answer is ignored.
            String apk = PAGE + "download/" + tag + "/ScreenLingo-" + version + ".apk";
            String digest = assets.get(apk);
            boolean known = digest != null && digest.matches("sha256:[0-9a-fA-F]{64}");
            sha256 = known ? digest.substring(7).toLowerCase(Locale.ROOT) : null;
            url = known ? apk : PAGE + "tag/" + tag;
            notes = new ArrayList<>();
            for (String line : body.split("\\r?\\n")) {
                Matcher m = BULLET.matcher(line);
                if (m.matches() && notes.size() < MAX_NOTES) notes.add(m.group(1).replaceAll("\\*\\*|`", "").trim());
            }
        }
    }

    interface Source {
        Release latest(String server) throws Exception;
    }

    /** The answer of the first server that has one. */
    static Release firstAnswer(Source source) throws Exception {
        Exception error = null;
        for (String server : SOURCES) {
            try {
                return source.latest(server);
            } catch (Exception e) {
                error = e;
            }
        }
        throw error;
    }

    /** Compares as numbers; a beta of 1.2.0 is older than 1.2.0 itself. */
    static boolean newer(String latest, String current) {
        Matcher a = VERSION.matcher(latest);
        Matcher b = VERSION.matcher(current);
        if (!a.matches() || !b.matches()) return false;
        for (int i = 1; i <= 3; i++) {
            int order = Integer.compare(Integer.parseInt(a.group(i)), Integer.parseInt(b.group(i)));
            if (order != 0) return order > 0;
        }
        return a.group(4) == null && b.group(4) != null;
    }

    static boolean due(long now, long checked) {
        return now < checked || now - checked >= DAY;
    }

    /** asked: the user pressed the button, so a skipped version is shown too. */
    static boolean offered(String latest, String current, String skipped, boolean asked) {
        return newer(latest, current) && (asked || !latest.equals(skipped));
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("update_check", Context.MODE_PRIVATE);
    }

    static boolean enabled(Context c) {
        return !prefs(c).getBoolean("off", false);
    }

    static void setEnabled(Context c, boolean on) {
        prefs(c).edit().putBoolean("off", !on).apply();
        if (!on) pending = null;
    }

    /** Called when the home screen opens: looks in the background when today's look has not been done. */
    static void start(Context context) {
        Context c = context.getApplicationContext();
        if (running || !enabled(c) || !due(System.currentTimeMillis(), prefs(c).getLong("checked", 0))) return;
        running = true;
        MAIN.postDelayed(() -> look(c, false, release -> {
            running = false;
            if (release == null || !enabled(c)) return;
            pending = release;
            if (onPending != null) onPending.run();
        }, () -> running = false), FIRST_LOOK); // offline: the next start tries again
    }

    /** The home screen came to the front (what to run when a release is waiting), or left it (null). */
    static void setHomeInFront(Runnable show) {
        onPending = show;
        if (show != null && pending != null) show.run();
    }

    static Release pending() {
        return pending;
    }

    /** The "Check now" button: found gets the newer release, or null when the app is up to date. */
    static void checkNow(Context context, Consumer<Release> found, Runnable failed) {
        look(context.getApplicationContext(), true, found, failed);
    }

    private static void look(Context c, boolean asked, Consumer<Release> found, Runnable failed) {
        Thread t = new Thread(() -> {
            try {
                Release latest = firstAnswer(UpdateCheck::fetch);
                SharedPreferences p = prefs(c);
                p.edit().putLong("checked", System.currentTimeMillis()).apply();
                boolean offer = offered(latest.version, WhatsNew.version(c), p.getString("skipped", ""), asked);
                MAIN.post(() -> found.accept(offer ? latest : null));
            } catch (Exception e) {
                MAIN.post(failed);
            }
        }, "update-check");
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private static Release fetch(String server) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(server + "/repos/" + REPO + "/releases/latest").openConnection();
        try {
            h.setConnectTimeout(15_000);
            h.setReadTimeout(15_000);
            h.setRequestProperty("Accept", "application/vnd.github+json");
            h.setRequestProperty("User-Agent", "reefora-update");
            if (h.getResponseCode() != 200) throw new IOException("the server answered " + h.getResponseCode());
            try (InputStream in = h.getInputStream(); Scanner all = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
                return parse(new JSONObject(all.next()));
            }
        } finally {
            h.disconnect();
        }
    }

    private static Release parse(JSONObject json) throws IOException {
        Map<String, String> assets = new HashMap<>(); // address and digest
        JSONArray list = json.optJSONArray("assets");
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject asset = list.optJSONObject(i);
            if (asset != null) assets.put(asset.optString("browser_download_url"), asset.optString("digest"));
        }
        return new Release(json.optString("tag_name"), json.optBoolean("draft") || json.optBoolean("prerelease"),
                json.optString("body"), assets);
    }

    /** The pop-up. The caller dismisses it when its screen goes away. */
    static AlertDialog show(Activity a, Release release) {
        StringBuilder text = new StringBuilder(a.getString(R.string.update_current, WhatsNew.version(a)));
        if (!release.notes.isEmpty()) text.append('\n');
        for (String note : release.notes) text.append("\n\u2022 ").append(note);
        return new AlertDialog.Builder(a)
                .setTitle(a.getString(R.string.update_title, release.version))
                .setMessage(text)
                .setNeutralButton(R.string.update_skip, (d, w) -> {
                    prefs(a).edit().putString("skipped", release.version).apply();
                    pending = null;
                })
                .setNegativeButton(R.string.update_later, (d, w) -> pending = null)
                .setPositiveButton(release.sha256 != null ? R.string.update_install : R.string.update_open_page, (d, w) -> {
                    pending = null;
                    if (release.sha256 != null) UpdateInstall.start(a, release.url, release.sha256);
                    else open(a, release.url);
                })
                .setOnCancelListener(d -> pending = null)
                .show();
    }

    static void openPage(Activity a) {
        open(a, PAGE + "latest");
    }

    private static void open(Activity a, String url) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (RuntimeException e) {
            Toast.makeText(a, R.string.no_browser, Toast.LENGTH_LONG).show();
        }
    }
}
