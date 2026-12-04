package com.malbers.addmycoverart.core;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 1.1.5 (Václav H.'s suggestion, 2026-12-03; Michael: "This way the user is always in control"): deleting ONE picture,
 * only when the user asks for it in the full-screen viewer and confirms. The app's first delete, so the rules are
 * here, small and tested:
 * - pictures only (by extension); a music file is never deletable, whatever is passed in;
 * - only inside this album's own folder or its scan folders (checked on canonical paths, so "../" can't escape);
 * - the cover is deletable, but callers must say so first ({@link #isCover}).
 */
public final class PictureDelete {
    private PictureDelete() {}

    static final Set<String> PICTURE_EXT = new HashSet<>(Arrays.asList("jpg", "jpeg", "png", "webp", "gif", "bmp"));

    public static boolean isPicture(File f) {
        String n = f.getName().toLowerCase(Locale.ROOT);
        int dot = n.lastIndexOf('.');
        return dot > 0 && PICTURE_EXT.contains(n.substring(dot + 1));
    }

    /** A picture file inside the album's folder (its Scan/Scans/Artwork folders included), never anything else. */
    public static boolean deletable(Album a, File f) {
        if (a == null || f == null || !f.isFile() || !isPicture(f)) return false;
        try {
            String path = f.getCanonicalPath();
            if (a.sharedIso) {
                // an ISO sharing its folder owns only "<ISO name>.jpg" and Scan/<ISO name>/, never a neighbour's art
                if (path.equals(new File(a.dir, a.coverName()).getCanonicalPath())) return true;
                return path.startsWith(a.scanDir().getCanonicalPath() + File.separator);
            }
            String root = a.dir.getCanonicalPath() + File.separator;
            return path.startsWith(root);
        } catch (IOException e) {
            return false;
        }
    }

    /** The album's cover: what the Eversolo shows for it (folder.jpg, or "<ISO name>.jpg" for a shared ISO). */
    public static boolean isCover(Album a, File f) {
        if (a == null || f == null || !a.dir.equals(f.getParentFile())) return false;
        String n = f.getName().toLowerCase(Locale.ROOT);
        if (n.equals(a.coverName().toLowerCase(Locale.ROOT))) return true;
        return !a.sharedIso && SetCover.COVER.matcher(f.getName()).matches();   // folder/cover/front/album .jpg/.png
    }

    /** Deletes f only if {@link #deletable}; true when it is gone. */
    public static boolean delete(Album a, File f) {
        return deletable(a, f) && f.delete() && !f.exists();
    }
}
