package com.malbers.addmycoverart.core;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** 1.1.5: deleting one picture from the full-screen viewer (Václav H.). Pictures only, this album only. */
public class PictureDeleteTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private static File touch(File dir, String name) throws Exception {
        dir.mkdirs();
        File f = new File(dir, name);
        Files.write(f.toPath(), new byte[]{1, 2, 3});
        return f;
    }

    private Album album(File dir, File firstAudio, boolean sharedIso) {
        return new Album(dir, 10, firstAudio, null, false, sharedIso);
    }

    @Test public void picturesInTheAlbumAndItsScansAreDeletable() throws Exception {
        File dir = tmp.newFolder("Van Halen", "1984");
        File flac = touch(dir, "01 Jump.flac");
        Album a = album(dir, flac, false);
        File cover = touch(dir, "folder.jpg");
        File back = touch(new File(dir, "Scans"), "back.jpg");
        File art = touch(new File(dir, "Artwork"), "booklet 2.png");
        assertTrue(PictureDelete.deletable(a, cover));
        assertTrue(PictureDelete.deletable(a, back));
        assertTrue(PictureDelete.deletable(a, art));
        assertTrue(PictureDelete.delete(a, back));
        assertFalse(back.exists());
    }

    @Test public void musicIsNeverDeletable() throws Exception {
        File dir = tmp.newFolder("Album");
        File flac = touch(dir, "01 Track.flac");
        File iso = touch(dir, "Disc.iso");
        File cue = touch(dir, "Album.cue");
        File lrc = touch(dir, "01 Track.lrc");
        Album a = album(dir, flac, false);
        for (File f : new File[]{flac, iso, cue, lrc}) {
            assertFalse(f.getName(), PictureDelete.deletable(a, f));
            assertFalse(f.getName(), PictureDelete.delete(a, f));
            assertTrue(f.getName(), f.exists());
        }
    }

    @Test public void nothingOutsideTheAlbumFolder() throws Exception {
        File dir = tmp.newFolder("Music", "A");
        File other = touch(tmp.newFolder("Music", "B"), "folder.jpg");
        Album a = album(dir, touch(dir, "01.flac"), false);
        assertFalse(PictureDelete.deletable(a, other));
        assertFalse(PictureDelete.deletable(a, new File(dir, "../B/folder.jpg")));
        assertFalse(PictureDelete.delete(a, other));
        assertTrue(other.exists());
        assertFalse(PictureDelete.deletable(a, new File(dir, "missing.jpg")));
        assertFalse(PictureDelete.deletable(null, other));
    }

    @Test public void coverIsRecognised() throws Exception {
        File dir = tmp.newFolder("Album");
        Album a = album(dir, touch(dir, "01.flac"), false);
        assertTrue(PictureDelete.isCover(a, touch(dir, "folder.jpg")));
        assertTrue(PictureDelete.isCover(a, touch(dir, "cover.png")));
        assertFalse(PictureDelete.isCover(a, touch(dir, "back.jpg")));
        assertFalse(PictureDelete.isCover(a, touch(new File(dir, "Scans"), "folder.jpg")));
    }

    @Test public void sharedIsoCoverIsItsOwnPicture() throws Exception {
        File dir = tmp.newFolder("ISO", "Depeche Mode");
        File iso = touch(dir, "Violator.iso");
        touch(dir, "Ultra.iso");
        Album a = album(dir, iso, true);
        File own = touch(dir, "Violator.jpg"), neighbour = touch(dir, "Ultra.jpg");
        assertTrue(PictureDelete.isCover(a, own));
        assertFalse(PictureDelete.isCover(a, neighbour));
        assertFalse(PictureDelete.isCover(a, touch(dir, "folder.jpg")));
        assertTrue(PictureDelete.deletable(a, own));
        assertTrue(PictureDelete.deletable(a, touch(a.scanDir(), "back.jpg")));
        assertFalse("a neighbour's cover", PictureDelete.deletable(a, neighbour));
        assertFalse("a neighbour's scans", PictureDelete.deletable(a, touch(new File(a.scanDir().getParentFile(), "Ultra"), "back.jpg")));
    }
}
