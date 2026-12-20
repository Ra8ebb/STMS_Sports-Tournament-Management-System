package com.stms.model.organization;

import com.stms.model.DomainException;
import com.stms.model.competition.Match;
import com.stms.model.competition.Tournament;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Venue – a playing venue with its availability (CRC card "Venue").
 * R4: asks each of its Matches whether a time slot overlaps.
 */
@Entity
@Table(name = "venues")
public class Venue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "venue_id")
    private Long venueId;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 150)
    private String location;

    @Column(name = "venue_type", nullable = false, length = 80)
    private String venueType;

    @Column(name = "is_available", nullable = false)
    private Boolean isAvailable = true;

    /** Match played at 0..1 Venue (inverse side). */
    @OneToMany(mappedBy = "venue")
    private List<Match> matches = new ArrayList<>();

    /** Tournament uses 1..* Venue (inverse side) – R3. */
    @ManyToMany(mappedBy = "venues")
    private List<Tournament> tournaments = new ArrayList<>();

    /** Serialises concurrent bookings of the same venue (optimistic lock). */
    @Version
    private Long version;

    protected Venue() {
    }

    public Venue(String name, String location, String venueType) {
        updateDetails(name, location, venueType);
    }

    public void updateDetails(String name, String location, String venueType) {
        if (name == null || name.isBlank() || name.trim().length() > 150) {
            throw DomainException.invalid("Venue name is required (max 150 characters).");
        }
        if (location == null || location.isBlank() || location.trim().length() > 150) {
            throw DomainException.invalid("Venue location is required (max 150 characters).");
        }
        if (venueType == null || venueType.isBlank() || venueType.trim().length() > 80) {
            throw DomainException.invalid("Venue type is required (max 80 characters).");
        }
        this.name = name.trim();
        this.location = location.trim();
        this.venueType = venueType.trim();
    }

    /** R2 – change its availability. */
    public void setAvailability(boolean available) {
        this.isAvailable = available;
    }

    /** R4 – a slot is free when the venue is available and none of its matches overlaps it. */
    public boolean isSlotFree(LocalDate date, LocalTime startTime, LocalTime endTime) {
        if (!Boolean.TRUE.equals(isAvailable)) {
            return false;
        }
        return matches.stream().noneMatch(m -> m.overlaps(date, startTime, endTime));
    }

    /** Keeps the inverse side of "Match played at Venue" in sync (called by Match). */
    public void attachMatch(Match match) {
        if (!matches.contains(match)) {
            matches.add(match);
        }
    }

    public void detachMatch(Match match) {
        matches.remove(match);
    }

    public Long getVenueId() {
        return venueId;
    }

    public String getName() {
        return name;
    }

    public String getLocation() {
        return location;
    }

    public String getVenueType() {
        return venueType;
    }

    public boolean isAvailable() {
        return Boolean.TRUE.equals(isAvailable);
    }

    public List<Match> getMatches() {
        return Collections.unmodifiableList(matches);
    }

    public List<Tournament> getTournaments() {
        return Collections.unmodifiableList(tournaments);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Venue other)) return false;
        return venueId != null && venueId.equals(other.getVenueId());
    }

    @Override
    public int hashCode() {
        return Venue.class.hashCode();
    }
}
