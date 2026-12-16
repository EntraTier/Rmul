package com.entratier.rmul.update;

import android.os.Handler;
import android.os.Looper;

import com.entratier.rmul.BuildConfig;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class GithubReleaseChecker {
    private static final String RELEASES_API =
            "https://api.github.com/repos/EntraTier/Rmul/releases?per_page=10";
    private static final String DOWNLOAD_PREFIX =
            "https://github.com/EntraTier/Rmul/releases/download/";

    private GithubReleaseChecker() { }

    public interface Callback {
        void onComplete(Release release, String error);
    }

    public static final class Release {
        public final String tag;
        public final String pageUrl;
        public final String apkUrl;
        public final String notes;

        Release(String tag, String pageUrl, String apkUrl, String notes) {
            this.tag = tag;
            this.pageUrl = pageUrl;
            this.apkUrl = apkUrl;
            this.notes = notes;
        }
    }

    public static void checkLatest(Callback callback) {
        Thread thread = new Thread(() -> {
            Release result = null;
            String error = null;
            try {
                result = fetchLatestNewerRelease();
            } catch (Exception exception) {
                error = exception.getMessage() == null
                        ? exception.getClass().getSimpleName()
                        : exception.getMessage();
            }

            Release finalResult = result;
            String finalError = error;
            new Handler(Looper.getMainLooper()).post(
                    () -> callback.onComplete(finalResult, finalError));
        }, "rmul-github-update-check");
        thread.setDaemon(true);
        thread.start();
    }

    private static Release fetchLatestNewerRelease() throws Exception {
        HttpURLConnection connection =
                (HttpURLConnection) new URL(RELEASES_API).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(12000);
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        connection.setRequestProperty("User-Agent", "RMUL-Android-Update-Checker");

        try {
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("GitHub returned HTTP " + status);
            }

            StringBuilder body = new StringBuilder();
            try (InputStream input = connection.getInputStream();
                 BufferedReader reader = new BufferedReader(
                         new InputStreamReader(input, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    body.append(line);
                }
            }

            JSONArray releases = new JSONArray(body.toString());
            for (int i = 0; i < releases.length(); i++) {
                JSONObject item = releases.optJSONObject(i);
                if (item == null || item.optBoolean("draft", false)) continue;

                String tag = item.optString("tag_name", "");
                if (tag.isEmpty()
                        || compareVersions(tag, BuildConfig.VERSION_NAME) <= 0) {
                    continue;
                }

                JSONArray assets = item.optJSONArray("assets");
                if (assets == null) continue;
                String apkUrl = null;
                for (int j = 0; j < assets.length(); j++) {
                    JSONObject asset = assets.optJSONObject(j);
                    if (asset == null) continue;
                    String name = asset.optString("name", "");
                    String candidate = asset.optString("browser_download_url", "");
                    if ("app-debug.apk".equals(name)
                            && candidate.startsWith(DOWNLOAD_PREFIX)
                            && candidate.endsWith(".apk")) {
                        apkUrl = candidate;
                        break;
                    }
                }
                if (apkUrl == null) continue;

                return new Release(
                        tag,
                        item.optString("html_url", ""),
                        apkUrl,
                        item.optString("body", ""));
            }
            return null;
        } finally {
            connection.disconnect();
        }
    }

    private static int compareVersions(String left, String right) {
        String a = stripPrefix(left);
        String b = stripPrefix(right);
        String[] aParts = a.split("-", 2);
        String[] bParts = b.split("-", 2);
        int[] aCore = parseCore(aParts[0]);
        int[] bCore = parseCore(bParts[0]);
        if (aCore == null || bCore == null) return a.compareTo(b);

        for (int i = 0; i < 3; i++) {
            if (aCore[i] != bCore[i]) {
                return Integer.compare(aCore[i], bCore[i]);
            }
        }

        boolean aPre = aParts.length > 1;
        boolean bPre = bParts.length > 1;
        if (!aPre && !bPre) return 0;
        if (!aPre) return 1;
        if (!bPre) return -1;

        String[] aIdentifiers = aParts[1].split("\\.");
        String[] bIdentifiers = bParts[1].split("\\.");
        int count = Math.min(aIdentifiers.length, bIdentifiers.length);
        for (int i = 0; i < count; i++) {
            String av = aIdentifiers[i];
            String bv = bIdentifiers[i];
            boolean an = av.matches("\\d+");
            boolean bn = bv.matches("\\d+");
            int comparison;
            if (an && bn) {
                comparison = Integer.compare(
                        Integer.parseInt(av), Integer.parseInt(bv));
            } else if (an != bn) {
                comparison = an ? -1 : 1;
            } else {
                comparison = av.compareTo(bv);
            }
            if (comparison != 0) return comparison;
        }
        return Integer.compare(aIdentifiers.length, bIdentifiers.length);
    }

    private static String stripPrefix(String version) {
        return version != null && version.startsWith("v")
                ? version.substring(1) : version;
    }

    private static int[] parseCore(String core) {
        String[] values = core.split("\\.");
        if (values.length != 3) return null;
        int[] parsed = new int[3];
        try {
            for (int i = 0; i < 3; i++) parsed[i] = Integer.parseInt(values[i]);
            return parsed;
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
