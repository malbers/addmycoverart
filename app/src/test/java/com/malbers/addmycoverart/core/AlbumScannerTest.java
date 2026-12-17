package com.malbers.addmycoverart.core;

import static org.junit.Assert.*;

import java.io.File;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class AlbumScannerTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private File dir(String path, String... files) throws Exception {
        File d = new File(tmp.getRoot(), path);
        assertTrue(d.isDirectory() || d.mkdirs());
        for (String f : files) {
            File x = new File(d, f);
            // picture names get real JPEG bytes: an empty art file no longer counts as a cover (1.1.0)
            if (AlbumScanner.isArtName(f)) java.nio.file.Files.write(x.toPath(), new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0});
            else assertTrue(x.createNewFile());
        }
        return d;
    }

    @Test
    public void classifiesAlbums() throws Exception {
        dir("Beatles/Help", "01.flac", "02.flac", "folder.jpg");
        dir("Beatles/Rubber Soul", "01.flac", "ALBUM.PNG");
        dir("Beatles/Revolver", "01.flac", "02.flac", "03.flac");
        dir("Notes", "notes.txt");
        ScanResult r = AlbumScanner.scan(tmp.getRoot());
        assertEquals(2, r.withArt.size());
        assertEquals(1, r.missing.size());
        Album rev = r.missing.get(0);
        assertEquals("Revolver", rev.dir.getName());
        assertEquals(3, rev.trackCount);
        assertEquals("01.flac", rev.firstAudio.getName());
        assertFalse(rev.hasArt());
        assertEquals("folder.jpg", r.withArt.get(0).existingArt);
    }

    @Test
    public void artOnlyInsideTracksStillCountsAsMissing() throws Exception {
        File d = dir("Roy Orbison/Best Of");
        java.nio.file.Files.write(new File(d, "01.flac").toPath(),
                TagReaderTest.flacWithPictures(3, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 7}));
        ScanResult r = AlbumScanner.scan(tmp.getRoot());
        assertEquals(1, r.missing.size());
        assertTrue(r.missing.get(0).embeddedArt);
    }

    @Test
    public void discFoldersAreSeparateAlbums() throws Exception {
        dir("The Beatles/1967-1970/Disc 1", "01.mp3");
        dir("The Beatles/1967-1970/Disc 2", "01.mp3");
        assertEquals(2, AlbumScanner.scan(tmp.getRoot()).missing.size());
    }

    @Test
    public void mp2FoldersAreAlbums() throws Exception {
        // 1.1.3: Michael's Oasis "Morning Glory" rip is MP2; it used to look like a folder with no music.
        dir("Oasis/(What's the Story) Morning Glory", "01 Hello.mp2", "02 Roll With It.MP2");
        dir("Oasis/Definitely Maybe", "01.mp2", "folder.jpg");
        ScanResult r = AlbumScanner.scan(tmp.getRoot());
        assertEquals(1, r.missing.size());
        assertEquals(1, r.withArt.size());
    }

    @Test
    public void moreFormatsCountAsMusic() {
        // 1.1.3: the common formats the scanner missed (old Windows rips, Dolby/DTS, lossless niche formats).
        for (String n : new String[]{"a.aac", "a.WMA", "a.aifc", "a.alac", "a.dts", "a.ac3", "a.eac3", "a.ec3",
                "a.mka", "a.mpc", "a.tak", "a.tta", "a.oga", "a.mp2"}) {
            assertTrue(n, AlbumScanner.isAudioName(n));
        }
        assertFalse(AlbumScanner.isAudioName("a.cue"));
        assertFalse(AlbumScanner.isAudioName("a.wvc"));
        assertFalse(AlbumScanner.isAudioName("a.log"));
    }

    @Test
    public void hiddenFoldersSkippedAndMissingRootIsEmpty() throws Exception {
        dir(".thumbnails", "x.flac");
        assertEquals(0, AlbumScanner.scan(tmp.getRoot()).missing.size());
        assertEquals(0, AlbumScanner.scan(new File(tmp.getRoot(), "nope")).missing.size());
    }

    @Test
    public void names() {
        assertTrue(AlbumScanner.isArtName("Folder.JPEG"));
        assertTrue(AlbumScanner.isArtName("front.png"));
        assertFalse(AlbumScanner.isArtName("folder-off.jpg"));
        assertFalse(AlbumScanner.isArtName("back.jpg"));
        assertTrue(AlbumScanner.isAudioName("x.DSF"));
        assertFalse(AlbumScanner.isAudioName("x.cue"));
    }

    @Test
    public void protectedItunesFolderIsNotAlbumButIsRecognised() throws Exception {
        File only = dir("The Band/Big Pink", "01 Tears of Rage.m4p", "03 In a Station.m4p", "folder.jpg");
        File mixed = dir("The Band/Mixed", "01 a.m4p", "02 b.m4a");
        File none = dir("The Band/Empty", "folder.jpg");
        assertTrue(AlbumScanner.isProtectedName("01 X.M4P"));
        assertFalse(AlbumScanner.isAudioName("01 X.m4p"));
        assertTrue(AlbumScanner.holdsOnlyProtected(only));
        assertFalse(AlbumScanner.holdsOnlyProtected(mixed));
        assertFalse(AlbumScanner.holdsOnlyProtected(none));
    }
}
