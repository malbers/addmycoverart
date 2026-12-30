package com.malbers.addmycoverart.core;

/** The handful of tags the lookup needs, read from one audio file. Any field may be null. */
public final class Tags {
    public static final Tags EMPTY = new Tags(null, null, null, null, false);

    public final String album;
    public final String artist;
    public final String albumArtist;
    public final String mbAlbumId;
    public final boolean hasPicture;
    /** 1.1.9 (P3): Michael typed the artist and album himself; only these are searched, never the file or folder. */
    public final boolean typed;

    /** 1.1.9 Search by name: what was typed, and no MusicBrainz ID (the file's own may be the wrong album). */
    public static Tags typed(String artist, String album) {
        return new Tags(album.trim(), artist.trim(), null, null, false, true);
    }

    public Tags(String album, String artist, String albumArtist, String mbAlbumId, boolean hasPicture) {
        this(album, artist, albumArtist, mbAlbumId, hasPicture, false);
    }

    private Tags(String album, String artist, String albumArtist, String mbAlbumId, boolean hasPicture, boolean typed) {
        this.album = album;
        this.artist = artist;
        this.albumArtist = albumArtist;
        this.mbAlbumId = mbAlbumId;
        this.hasPicture = hasPicture;
        this.typed = typed;
    }

    /** Album artist when present, else track artist. */
    public String bestArtist() {
        return albumArtist != null ? albumArtist : artist;
    }
}
