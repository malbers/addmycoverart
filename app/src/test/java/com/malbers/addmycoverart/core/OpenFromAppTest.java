package com.malbers.addmycoverart.core;

import static org.junit.Assert.*;

import java.io.File;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** 1.1.6: EverSignal opens AddMyCoverArt on the playing album. */
public class OpenFromAppTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private File dir(String path, String... files) throws Exception {
        File d = new File(tmp.getRoot(), path);
        assertTrue(d.isDirectory() || d.mkdirs());
        for (String f : files) {
            File x = new File(d, f);
            if (AlbumScanner.isArtName(f)) java.nio.file.Files.write(x.toPath(), new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0});
            else assertTrue(x.createNewFile());
        }
        return d;
    }

    @Test public void playingTrackOpensItsAlbumFolder() throws Exception {
        File d = dir("Music/Agnes Obel/Aventine", "01.flac", "02.flac", "folder.jpg");
        Album a = OpenFromApp.albumFor(new File(d, "01.flac").getPath(), null);
        assertNotNull(a);
        assertEquals(d, a.dir);
        assertFalse(a.sharedIso);
    }

    @Test public void folderAloneIsEnough() throws Exception {
        File d = dir("Music/Aventine", "01.flac");
        assertEquals(d, OpenFromApp.albumFor(null, d.getPath()).dir);
    }

    @Test public void sharedIsoOpensThatIso() throws Exception {
        File d = dir("ISO/Pink Floyd", "Dark Side.iso", "Wish You Were Here.iso");
        Album a = OpenFromApp.albumFor(new File(d, "Wish You Were Here.iso").getPath() + "#3", null);
        assertNotNull(a);
        assertTrue(a.sharedIso);
        assertEquals("Wish You Were Here", a.isoBase());
    }

    @Test public void looseTracksBesideAlbumsFallBackToTheFolder() throws Exception {
        File d = dir("Music/Tests", "a.m4a");
        dir("Music/Tests/Album One", "01.flac");
        assertNull(OpenFromApp.albumFor(new File(d, "a.m4a").getPath(), null));
        assertEquals(d, OpenFromApp.folderFor(new File(d, "a.m4a").getPath(), null));
    }

    @Test public void missingOrStreamPathsGiveNothing() {
        assertNull(OpenFromApp.albumFor(null, null));
        assertNull(OpenFromApp.albumFor("/nowhere/at/all.flac", null));
    }

    @Test public void cleanStripsOnlyAfterIso() {
        assertEquals("/m/a.iso", OpenFromApp.clean("/m/a.iso#2"));
        assertEquals("/m/a.iso", OpenFromApp.clean("/m/A.ISO".toLowerCase()));
        assertEquals("/m/a.flac", OpenFromApp.clean("/m/a.flac"));
        assertEquals("/m/a.isolated/x.flac", OpenFromApp.clean("/m/a.isolated/x.flac"));
    }

    @Test public void extrasMatchWhatEverSignalSends() {
        assertEquals("com.malbers.addmycoverart.extra.ALBUM_DIR", OpenFromApp.EXTRA_ALBUM_DIR);
        assertEquals("com.malbers.addmycoverart.extra.TRACK_PATH", OpenFromApp.EXTRA_TRACK_PATH);
    }
}
