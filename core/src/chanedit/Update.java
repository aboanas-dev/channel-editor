package chanedit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Parsing for the two public feeds, kept free of any platform code so it can be tested
 * offline:
 *  - the app's own release info (GitHub releases API), for the update check;
 *  - the public channel-file manifest, for the optional "bring new files" button.
 *
 * Only data fields are read. The manifest also carries the other app's control fields
 * (licensing, bans, forced updates); they are deliberately ignored here: nothing from
 * that file may switch anything in our app on or off.
 */
public final class Update {

    private Update() {}

    // ---------------------------------------------------------------- app release

    public static final class Release {
        public final String tag, title, apkUrl, notes;
        public final long size;

        Release(String tag, String title, String apkUrl, long size, String notes) {
            this.tag = tag; this.title = title; this.apkUrl = apkUrl; this.size = size; this.notes = notes;
        }

        public boolean usable() { return apkUrl != null && !apkUrl.isEmpty(); }
    }

    /** Reads tag_name, name, body and the first .apk asset from a GitHub release JSON. */
    public static Release parseRelease(String json) {
        Object o = Json.parse(json);
        if (!(o instanceof Map)) return null;
        Map<String, Object> m = cast(o);
        String tag = Json.str(m, "tag_name", "");
        if (tag.isEmpty()) return null;
        String title = Json.str(m, "name", tag);
        String notes = Json.str(m, "body", "");
        Object a = m.get("assets");
        String url = "";
        long size = 0;
        if (a instanceof List) {
            for (Object x : (List<?>) a) {
                if (!(x instanceof Map)) continue;
                Map<String, Object> am = cast(x);
                String an = Json.str(am, "name", "");
                if (!an.toLowerCase(java.util.Locale.ROOT).endsWith(".apk")) continue;
                url = Json.str(am, "browser_download_url", "");
                size = Json.num(am, "size", 0);
                break;
            }
        }
        return new Release(tag, title, url, size, notes);
    }

    /** "v22" / "22" / "V22-beta" -> 22. Returns 0 when there is no number. */
    public static int versionOf(String tag) {
        if (tag == null) return 0;
        int i = 0;
        while (i < tag.length() && !Character.isDigit(tag.charAt(i))) i++;
        int j = i;
        while (j < tag.length() && Character.isDigit(tag.charAt(j))) j++;
        if (j == i) return 0;
        try { return Integer.parseInt(tag.substring(i, j)); } catch (NumberFormatException e) { return 0; }
    }

    public static boolean isNewer(String tag, int currentVersion) {
        int v = versionOf(tag);
        return v > 0 && v > currentVersion;
    }

    // ------------------------------------------------------------ channel files

    public static final class FeedFile {
        public final String name, url, sha, group;
        public final long size;

        FeedFile(String name, String url, String sha, long size, String group) {
            this.name = name; this.url = url; this.sha = sha; this.size = size; this.group = group;
        }

        public String kind() {
            String n = name.toLowerCase(java.util.Locale.ROOT);
            if (n.endsWith(".bin") || n.endsWith(".chl") || n.endsWith(".db") || n.endsWith(".sdx")) return "قنوات";
            return "ملف";
        }
    }

    /**
     * Reads the file list only: name, url (base + asset), sha256 and size.
     * Entries without a name are skipped; unknown fields are ignored.
     */
    public static List<FeedFile> parseChannelManifest(String json) {
        List<FeedFile> out = new ArrayList<>();
        Object o = Json.parse(json);
        if (!(o instanceof Map)) return out;
        Map<String, Object> m = cast(o);
        String base = Json.str(m, "base", "");
        Object f = m.get("files");
        if (!(f instanceof List)) return out;
        for (Object x : (List<?>) f) {
            if (!(x instanceof Map)) continue;
            Map<String, Object> fm = cast(x);
            String name = Json.str(fm, "name", "");
            String asset = Json.str(fm, "asset", "");
            if (name.isEmpty() && asset.isEmpty()) continue;
            if (name.isEmpty()) {
                name = asset.contains("/") ? asset.substring(asset.lastIndexOf('/') + 1) : asset;
            }
            String url = Json.str(fm, "url", "");
            if (url.isEmpty() && !asset.isEmpty()) url = rawUrl(base, asset);
            if (url.isEmpty()) continue;
            out.add(new FeedFile(name, url, Json.str(fm, "sha256", ""), Json.num(fm, "size", 0),
                    Json.str(fm, "group", "")));
        }
        return out;
    }

    /** Joins a base URL and a repo-relative asset path without doubling slashes. */
    public static String rawUrl(String base, String asset) {
        if (base == null) base = "";
        if (asset == null) asset = "";
        while (asset.startsWith("/")) asset = asset.substring(1);
        if (base.isEmpty()) return asset;
        return base.endsWith("/") ? base + asset : base + "/" + asset;
    }

    public static final String RELEASES_API =
            "https://api.github.com/repos/aboanas-dev/channel-editor/releases/latest";
    public static final String CHANNEL_MANIFEST =
            "https://raw.githubusercontent.com/Abdelrahman1144/channel-editor/main/channel-files/manifest.json";

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Object o) { return (Map<String, Object>) o; }
}
