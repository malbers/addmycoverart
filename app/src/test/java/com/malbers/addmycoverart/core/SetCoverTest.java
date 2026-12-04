package com.malbers.addmycoverart.core;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** 1.1.5: Set as cover (Michael: "I'd want to set front-2.jpg to be front.jpg"). */
public class SetCoverTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private static File write(File dir, String name, int b) throws Exception {
        dir.mkdirs();
        File f = new File(dir, name);
        Files.write(f.toPath(), new byte[]{(byte) b, 2, 3});
        return f;
    }

    private Album album(File dir) throws Exception {
        return new Album(dir, 10, write(dir, "01 Jump.flac", 0), null, false, false);
    }

    @Test public void frontTwoBecomesFrontWhenThereIsNoCover() throws Exception {
        File dir = tmp.newFolder("Van Halen", "1984");
        Album a = album(dir);
        File f2 = write(dir, "front-2.jpg", 9);
        assertNull(SetCover.current(a));
        assertEquals("front.jpg", SetCover.target(a, f2).getName());
        File out = SetCover.apply(a, f2);
        assertEquals(new File(dir, "front.jpg"), out);
        assertFalse("renamed, not copied", f2.exists());
        assertEquals(9, Files.readAllBytes(out.toPath())[0]);
    }

    @Test public void otherPictureWithNoCoverBecomesFolderJpg() throws Exception {
        File dir = tmp.newFolder("A");
        Album a = album(dir);
        File back = write(dir, "booklet 1.jpeg", 5);
        assertEquals("folder.jpg", SetCover.target(a, back).getName());
    }

    @Test public void replacesTheExistingCoverKeepingItsName() throws Exception {
        File dir = tmp.newFolder("B");
        Album a = album(dir);
        File old = write(dir, "front.jpg", 1);
        File better = write(dir, "front-2.jpg", 7);
        assertEquals(old, SetCover.current(a));
        File out = SetCover.apply(a, better);
        assertEquals(old, out);
        assertEquals(7, Files.readAllBytes(old.toPath())[0]);
        assertFalse(better.exists());
    }

    @Test public void scansPictureIsCopiedUp() throws Exception {
        File dir = tmp.newFolder("C");
        Album a = album(dir);
        File s = write(new File(dir, "Scans"), "front.jpg", 4);
        File out = SetCover.apply(a, s);
        assertEquals(new File(dir, "folder.jpg"), out);
        assertTrue("the Scans picture stays", s.exists());
        assertEquals(4, Files.readAllBytes(out.toPath())[0]);
    }

    @Test public void coverRankMatchesTheScanner() throws Exception {
        File dir = tmp.newFolder("D");
        Album a = album(dir);
        write(dir, "front.jpg", 1);
        File folder = write(dir, "folder.jpg", 2);
        assertEquals(folder, SetCover.current(a));
    }

    @Test public void notOfferedForTheCoverMusicOrOtherFormats() throws Exception {
        File dir = tmp.newFolder("E");
        Album a = album(dir);
        File cover = write(dir, "folder.jpg", 1);
        assertFalse(SetCover.canSet(a, cover));
        assertFalse(SetCover.canSet(a, new File(dir, "01 Jump.flac")));
        assertFalse(SetCover.canSet(a, write(dir, "art.webp", 1)));
        assertNull(SetCover.apply(a, new File(dir, "01 Jump.flac")));
        assertTrue(new File(dir, "01 Jump.flac").exists());
    }

    @Test public void sharedIsoUsesItsOwnName() throws Exception {
        File dir = tmp.newFolder("ISO", "DM");
        File iso = write(dir, "Violator.iso", 0);
        write(dir, "Ultra.iso", 0);
        write(dir, "Ultra.jpg", 3);
        Album a = new Album(dir, 9, iso, null, false, true);
        File s = write(a.scanDir(), "front.jpg", 6);
        assertNull("a neighbour's cover is not this album's", SetCover.current(a));
        assertEquals("Violator.jpg", SetCover.target(a, s).getName());
        assertEquals(new File(dir, "Violator.jpg"), SetCover.apply(a, s));
        assertEquals(3, Files.readAllBytes(new File(dir, "Ultra.jpg").toPath())[0]);
    }
}
