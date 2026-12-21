package app.revanced.extension.krokette.syncsharelinks;

/** Plain JVM checks of the extension's pure logic (no Android needed). Run: java -cp ... ShareLinksTest */
public final class ShareLinksTest {
    private static int failures;

    private static void check(String what, Object actual, Object expected) {
        boolean ok = expected == null ? actual == null : expected.equals(actual);
        System.out.println((ok ? "PASS " : "FAIL ") + what + (ok ? "" : ": got " + actual + ", expected " + expected));
        if (!ok) {
            failures++;
        }
    }

    public static void main(String[] args) {
        // Share links of user pages are recognized, in the forms Sync passes to its router.
        String share = "https://www.reddit.com/u/example_user/s/AbCdEf1234";
        check("u share", ShareLinks.shareRequest(share), share);
        check("user share", ShareLinks.shareRequest("https://www.reddit.com/user/other_user/s/GhIjKl5678"),
                "https://www.reddit.com/u/other_user/s/GhIjKl5678");
        check("http, no www, trailing slash and query",
                ShareLinks.shareRequest("http://reddit.com/u/a_b-c/s/XyZ09/?utm_source=share"),
                "https://www.reddit.com/u/a_b-c/s/XyZ09");
        check("other subdomain", ShareLinks.shareRequest("https://new.reddit.com/u/x/s/abc"),
                "https://www.reddit.com/u/x/s/abc");
        check("relative", ShareLinks.shareRequest("/u/x/s/abc"), "https://www.reddit.com/u/x/s/abc");
        check("scheme-relative", ShareLinks.shareRequest("//www.reddit.com/u/x/s/abc"),
                "https://www.reddit.com/u/x/s/abc");

        // Everything else is left to Sync and the official patches.
        check("subreddit share is the official patch's", ShareLinks.shareRequest("https://www.reddit.com/r/x/s/abc"),
                null);
        check("multi link", ShareLinks.shareRequest("https://www.reddit.com/user/x/m/y/"), null);
        check("user page", ShareLinks.shareRequest("https://www.reddit.com/u/x/"), null);
        check("other host", ShareLinks.shareRequest("https://evilreddit.com/u/x/s/abc"), null);
        check("host lookalike", ShareLinks.shareRequest("https://reddit.com.evil.com/u/x/s/abc"), null);
        check("extra path", ShareLinks.shareRequest("https://www.reddit.com/u/x/s/abc/def"), null);
        check("odd id", ShareLinks.shareRequest("https://www.reddit.com/u/x/s/a%2Fb"), null);
        check("null", ShareLinks.shareRequest(null), null);

        // Where Reddit redirects, as seen on 21-12-2026.
        check("resolved multi",
                ShareLinks.resolvedLink("https://www.reddit.com/user/example_user/m/my_multi/?share_id=AbCdEfGhIjKlMnOpQrStU"
                        + "&utm_content=1&utm_medium=ios_app&utm_name=ioscss&utm_source=share&utm_term=1"),
                "https://www.reddit.com/user/example_user/m/my_multi/");
        check("unknown id goes to the profile", ShareLinks.resolvedLink("https://www.reddit.com/u/example_user/"),
                "https://www.reddit.com/u/example_user/");
        check("relative location", ShareLinks.resolvedLink("/user/x/comments/abc/title/?share_id=1"),
                "https://www.reddit.com/user/x/comments/abc/title/");
        check("host forced to www", ShareLinks.resolvedLink("https://old.reddit.com/r/test/comments/abc/"),
                "https://www.reddit.com/r/test/comments/abc/");
        check("fragment dropped", ShareLinks.resolvedLink("https://www.reddit.com/user/x/m/y#top"),
                "https://www.reddit.com/user/x/m/y");
        check("off reddit", ShareLinks.resolvedLink("https://example.com/user/x/m/y/"), null);
        check("lookalike host", ShareLinks.resolvedLink("https://reddit.com.evil.com/user/x/m/y/"), null);
        check("scheme-relative off reddit", ShareLinks.resolvedLink("//evil.com/user/x/m/y/"), null);
        check("other scheme", ShareLinks.resolvedLink("javascript://www.reddit.com/x"), null);
        check("odd path", ShareLinks.resolvedLink("https://www.reddit.com/user/x/m/y'\"<>"), null);
        check("loop", ShareLinks.resolvedLink("https://www.reddit.com/u/x/s/abc"), null);
        check("empty", ShareLinks.resolvedLink(""), null);
        check("null location", ShareLinks.resolvedLink(null), null);

        // Multireddit links lose their query, other links keep it.
        check("multi query stripped",
                ShareLinks.cleanLink("https://www.reddit.com/user/x/m/my_multi/?share_id=a&utm_term=1"),
                "https://www.reddit.com/user/x/m/my_multi/");
        check("multi without slash", ShareLinks.cleanLink("https://reddit.com/u/x/m/y?share_id=a"),
                "https://reddit.com/u/x/m/y");
        check("multi fragment", ShareLinks.cleanLink("https://www.reddit.com/user/x/m/y/#x"),
                "https://www.reddit.com/user/x/m/y/");
        check("plain multi untouched", ShareLinks.cleanLink("https://www.reddit.com/user/x/m/y/"),
                "https://www.reddit.com/user/x/m/y/");
        check("comment link keeps its query",
                ShareLinks.cleanLink("https://www.reddit.com/r/x/comments/abc/t/def/?context=3"),
                "https://www.reddit.com/r/x/comments/abc/t/def/?context=3");
        check("null link", ShareLinks.cleanLink(null), null);

        if (failures > 0) {
            System.out.println(failures + " failed");
            System.exit(1);
        }
        System.out.println("All passed");
    }
}
