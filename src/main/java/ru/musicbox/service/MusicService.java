
package ru.musicbox.service;

import org.springframework.stereotype.Service;
import ru.musicbox.api.MusicApiClient;
import ru.musicbox.api.MusicParser;
import ru.musicbox.model.Album;
import ru.musicbox.model.Artist;
import ru.musicbox.model.Track;

import java.io.IOException;
import java.util.List;

/**
 * Поиск и получение музыкальной информации.
 */
@Service
public class MusicService {
    private final MusicApiClient apiClient;
    private final MusicParser parser;

    public MusicService(MusicApiClient apiClient, MusicParser parser) {
        this.apiClient = apiClient;
        this.parser = parser;
    }

    public List<Artist> searchArtists(String query, int offset)
            throws IOException, InterruptedException {
        return parser.parseArtists(apiClient.searchArtists(query, offset));
    }

    public List<Album> searchAlbums(String query)
            throws IOException, InterruptedException {
        return parser.parseAlbums(apiClient.searchAlbums(query));
    }

    public List<Track> searchTracks(String query)
            throws IOException, InterruptedException {
        return parser.parseTracks(apiClient.searchTracks(query));
    }

    public Artist getArtist(String id)
            throws IOException, InterruptedException {
        return parser.parseArtist(apiClient.getArtist(id));
    }

    /**
     * Получает альбомы конкретного исполнителя.
     */
    public List<Album> getArtistAlbums(String artistId)
            throws IOException, InterruptedException {
        return parser.parseAlbums(apiClient.getArtistAlbums(artistId));
    }

    /**
     * Получает альбом и загружает список его композиций.
     */
    public Album getAlbum(String id)
            throws IOException, InterruptedException {

        Album album = parser.parseAlbum(apiClient.getReleaseGroup(id));

        if (album.getReleaseId() == null) {
            return album;
        }

        List<Track> tracks = parser.parseReleaseTracks(
                apiClient.getRelease(album.getReleaseId())
        );

        return new Album(
                album.getId(),
                album.getReleaseId(),
                album.getTitle(),
                album.getArtistId(),
                album.getArtistName(),
                album.getReleaseYear(),
                tracks
        );
    }

    public Track getTrack(String id)
            throws IOException, InterruptedException {
        return parser.parseTrack(apiClient.getRecording(id));
    }
}
