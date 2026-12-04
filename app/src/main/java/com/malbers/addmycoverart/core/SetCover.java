package com.malbers.addmycoverart.core;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 1.1.5 (Michael, 2026-12-04, after deleting front.jpg in a test: "I'd want to set front-2.jpg to be front.jpg"):
 * make the picture on screen the album's cover. Only on the user's tap and confirm, like Delete.
 * - A picture in the album's own folder is RENAMED to the cover name (no duplicate left behind).
 * - A picture in Scans/ is COPIED up as the cover; the Scans picture stays.
 * - Cover name: the existing cover's own name (it is replaced in place, after a confirm that names it);
 *   with no cover, "front.jpg" for a "front-N" copy, else "folder.jpg" (what the app saves); an ISO sharing its
 *   folder always uses "<ISO name>.jpg". The extension follows the picture (.png stays .png).
 * Same names and order the scanner counts as a cover (AlbumScanner.ART): folder, cover, front, album.
 */
public final class SetCover {
    private SetCover() {}

    static final Pattern COVER = Pattern.compile("(?i)(folder|cover|front|album)\\.(jpe?g|png)");
    private static final Pattern FRONT_N = Pattern.compile("(?i)front[-_ ]?\\(?\\d+\\)?\\.(jpe?g|png)");

    /** The album's current cover file, or null. */
    public static File current(Album a) {
        if (a.sharedIso) {
            File own = new File(a.dir, a.coverName());
            return own.isFile() ? own : null;
        }
        File[] fs = a.dir.listFiles();
        if (fs == null) return null;
        File best = null;
        int bestRank = 99;
        for (File f : fs) {
            if (!f.isFile() || !COVER.matcher(f.getName()).matches()) continue;
            String l = f.getName().toLowerCase(Locale.ROOT);
            int r = l.startsWith("folder") ? 0 : l.startsWith("cover") ? 1 : l.startsWith("front") ? 2 : 3;
            if (r < bestRank) { best = f; bestRank = r; }
        }
        return best;
    }

    /** Where picture f would go as the cover. */
    public static File target(Album a, File f) {
        File cur = current(a);
        if (cur != null) return cur;
        if (a.sharedIso) return new File(a.dir, a.coverName());
        String ext = ext(f);
        Matcher m = FRONT_N.matcher(f.getName());
        return new File(a.dir, (m.matches() ? "front" : "folder") + "." + ext);
    }

    /** Offered for a JPG/PNG of this album that isn't already the cover (the formats the scanner counts as a cover). */
    public static boolean canSet(Album a, File f) {
        return PictureDelete.deletable(a, f) && !isCover(a, f) && ext(f).matches("jpg|png");
    }

    /** Is f already the cover? (Then the action isn't offered.) */
    public static boolean isCover(Album a, File f) {
        File cur = current(a);
        return cur != null && cur.equals(f);
    }

    /**
     * Makes f the cover at {@link #target}. Only for a picture of this album ({@link PictureDelete#deletable}).
     * Returns the cover file, or null if nothing changed.
     */
    public static File apply(Album a, File f) throws IOException {
        if (!canSet(a, f)) return null;
        File to = target(a, f);
        if (!a.dir.equals(to.getParentFile()) || !PictureDelete.isPicture(to)) return null;
        boolean sameFolder = a.dir.equals(f.getParentFile());
        if (sameFolder) {
            // rename in place: replace an existing cover atomically where the file system allows
            Files.move(f.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } else {
            File tmp = new File(a.dir, "." + to.getName() + ".tmp");
            Files.copy(f.toPath(), tmp.toPath(), StandardCopyOption.REPLACE_EXISTING);
            Files.move(tmp.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        return to.isFile() ? to : null;
    }

    private static String ext(File f) {
        String n = f.getName().toLowerCase(Locale.ROOT);
        int dot = n.lastIndexOf('.');
        String e = dot > 0 ? n.substring(dot + 1) : "jpg";
        return e.equals("jpeg") ? "jpg" : e;
    }
}
