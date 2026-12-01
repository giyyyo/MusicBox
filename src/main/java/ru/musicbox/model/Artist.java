package ru.musicbox.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Музыкальный исполнитель или группа.
 */
public class Artist {
    private final String id;
    private final String name;
    private final String type;
    private final String country;
    private final String beginDate;
    private final String endDate;
    private final List<String> genres;
    private final List<String> members;

    public Artist(String id, String name, String type, String country,
                  String beginDate, String endDate,
                  List<String> genres, List<String> members) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.country = country;
        this.beginDate = beginDate;
        this.endDate = endDate;
        this.genres = genres == null ? new ArrayList<>() : new ArrayList<>(genres);
        this.members = members == null ? new ArrayList<>() : new ArrayList<>(members);
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getType() { return type; }
    public String getCountry() { return country; }
    public String getBeginDate() { return beginDate; }
    public String getEndDate() { return endDate; }
    public List<String> getGenres() { return new ArrayList<>(genres); }
    public List<String> getMembers() { return new ArrayList<>(members); }
}
