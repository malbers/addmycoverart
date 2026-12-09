package com.malbers.addmycoverart.core;

import java.io.File;
import java.util.Locale;

/**
 * 1.1.6 (Michael 2026-12-09): EverSignal's "More art" card opens AddMyCoverArt on the album that is playing, so you
 * land on its album page with Find more art one tap away. EverSignal sends the album folder and the playing file as
 * intent extras; an SACD ISO's album is the .iso itself when it shares its folder with other albums. Pure Java.
 */
public final class OpenFromApp {
    public static final String EXTRA_ALBUM_DIR = "com.malbers.addmycoverart.extra.ALBUM_DIR";
    public static final String EXTRA_TRACK_PATH = "com.malbers.addmycoverart.extra.TRACK_PATH";

    private OpenFromApp() {}

    /** The playing file, with anything a player adds after ".iso" (a track number, a path inside it) taken off. */
    static String clean(String path) {
        if (path == null) return null;
        String low = path.toLowerCase(Locale.ROOT);
        int i = low.lastIndexOf(".iso");
        if (i < 0) return path;
        int end = i + 4;
        if (end == path.length()) return path;
        char c = path.charAt(end);
        return c == '#' || c == '/' || c == '?' ? path.substring(0, end) : path;
    }

    /** The folder the album lives in: the playing file's folder, else the folder EverSignal sent; null = none. */
    public static File folderFor(String trackPath, String albumDir) {
        String t = clean(trackPath);
        File dir = t != null ? new File(t).getParentFile() : albumDir != null ? new File(albumDir) : null;
        return dir != null && dir.isDirectory() ? dir : null;
    }

    /**
     * The album to open, or null when the folder isn't one album (loose tracks beside album folders): then the caller
     * shows that folder instead.
     */
    public static Album albumFor(String trackPath, String albumDir) {
        File dir = folderFor(trackPath, albumDir);
        if (dir == null) return null;
        String t = clean(trackPath);
        File track = t == null ? null : new File(t);
        FolderSummary s = FolderSummary.of(dir);
        if (s.isAlbum()) return s.toAlbum();
        if (track != null && track.isFile() && track.getName().toLowerCase(Locale.ROOT).endsWith(".iso")) {
            String n = track.getName(), base = n.substring(0, n.length() - 4);
            return new Album(dir, 1, track, AlbumScanner.isoOwnArt(dir, base), false, true);
        }
        return null;
    }
}
