package app.revanced.extension.krokette.syncsharelinks;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hooked at the start of Sync's link router (y7.b.c, which logs "Opening link: ...").
 *
 * <p>Reddit's apps now share a multireddit, or anything else shared from a user page, as a short link
 * reddit.com/u/USER/s/ID. Sync (2023) has never heard of share links, and the official ReVanced patch "Fix /s/ links"
 * only resolves reddit.com/r/SUB/s/ID. So Sync opened these in its in-app browser. handleLink() asks Reddit where
 * the link goes and sends the address back to the router.
 *
 * <p>That address ends in ?share_id=...&utm_..., and Sync's multireddit pattern has to match the whole link, so it
 * doesn't accept one with a query: cleanLink() strips it from multireddit links, wherever they come from (a post can
 * also link the long form directly).
 */
@SuppressWarnings("unused")
public final class ShareLinks {
    /** reddit.com/u/USER/s/ID or /user/USER/s/ID, with or without the host, as Sync passes it to the router. */
    private static final Pattern SHARE = Pattern.compile(
            "^(?:(?:https?:)?//(?:[a-z0-9-]+\\.)*reddit\\.com)?/(?:u|user)/([a-z0-9_-]{1,40})/s/([a-z0-9]{1,40})/?"
                    + "(?:[?#].*)?$",
            Pattern.CASE_INSENSITIVE);
    /** A multireddit link followed by a query or a fragment; group 1 is the link without them. */
    private static final Pattern MULTI_WITH_QUERY = Pattern.compile(
            "^((?:https?:)?//(?:[a-z0-9-]+\\.)*reddit\\.com/(?:u|user)/[a-z0-9_-]+/m/[a-z0-9_.+-]+/?)[?#].*$",
            Pattern.CASE_INSENSITIVE);
    /** What a resolved path may hold before it goes back to Sync. */
    private static final Pattern PATH = Pattern.compile("^/[A-Za-z0-9_.+%/-]*$");
    /** The one host share links are resolved on. */
    private static final String REDDIT = "https://www.reddit.com";
    private static final int TIMEOUT_MS = 8000;

    /**
     * A share link that couldn't be resolved goes back to the router once more, untouched, so Sync does what it
     * did before (its in-app browser). Only read and written on the main thread.
     */
    private static volatile String bypass;

    private ShareLinks() {
    }

    /** Multireddit links lose their query (?share_id=...), which Sync's pattern doesn't accept. */
    public static String cleanLink(String url) {
        if (url == null) {
            return null;
        }
        Matcher m = MULTI_WITH_QUERY.matcher(url);
        return m.matches() ? m.group(1) : url;
    }

    /**
     * True when the link is a user share link: it is then resolved in the background and reopened through the
     * router, and the router stops here. False lets the router go on as usual.
     */
    public static boolean handleLink(final Context context, final String url) {
        if (url == null) {
            return false;
        }
        if (url.equals(bypass)) {
            bypass = null;
            return false;
        }
        final String request = shareRequest(url);
        if (request == null) {
            return false;
        }
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            String target = null;
            try {
                target = resolvedLink(location(request));
            } catch (Throwable ignored) {
                // Network error or timeout: fall back to what Sync did before.
            }
            final String open = target;
            main.post(() -> {
                try {
                    if (open != null) {
                        y7.b.b(context, open);
                    } else {
                        bypass = url;
                        y7.b.b(context, url);
                    }
                } catch (Throwable ignored) {
                    bypass = null;
                }
            });
        }, "krokette-share-link").start();
        return true;
    }

    /** The URL to ask Reddit about, rebuilt from the user name and id only; null if the link isn't a user share. */
    static String shareRequest(String url) {
        if (url == null) {
            return null;
        }
        Matcher m = SHARE.matcher(url);
        return m.matches() ? REDDIT + "/u/" + m.group(1) + "/s/" + m.group(2) : null;
    }

    /**
     * Where Reddit sends a resolved share link, as a www.reddit.com link without query or fragment. Null when it
     * points off Reddit, holds anything unexpected, or is another share link (no loops).
     */
    static String resolvedLink(String location) {
        if (location == null || location.isEmpty()) {
            return null;
        }
        String absolute = location.startsWith("/") && !location.startsWith("//") ? REDDIT + location : location;
        URI uri;
        try {
            uri = new URI(absolute);
        } catch (Exception e) {
            return null;
        }
        String scheme = uri.getScheme();
        String host = uri.getHost();
        String path = uri.getRawPath();
        if (scheme == null || !(scheme.equalsIgnoreCase("https") || scheme.equalsIgnoreCase("http"))) {
            return null;
        }
        if (host == null) {
            return null;
        }
        host = host.toLowerCase(java.util.Locale.ROOT);
        if (!host.equals("reddit.com") && !host.endsWith(".reddit.com")) {
            return null;
        }
        if (path == null || !PATH.matcher(path).matches()) {
            return null;
        }
        String link = REDDIT + path;
        return shareRequest(link) != null ? null : link;
    }

    /** The Location header of the share link's redirect, without following it. */
    private static String location(String request) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(request).openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setRequestMethod("HEAD");
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            int code = connection.getResponseCode();
            return code >= 300 && code < 400 ? connection.getHeaderField("Location") : null;
        } finally {
            connection.disconnect();
        }
    }
}
