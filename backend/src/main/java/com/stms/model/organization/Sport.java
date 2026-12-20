package com.stms.model.organization;

import com.stms.model.DomainException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Sport – a supported sport with its team size and rules (CRC card "Sport").
 */
@Entity
@Table(name = "sports")
public class Sport {

    public static final int MAX_TEAM_SIZE = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "sport_id")
    private Long sportId;

    @Column(nullable = false, unique = true, length = 80)
    private String name;

    @Column(name = "team_size", nullable = false)
    private Integer teamSize;

    @Column(nullable = false, length = 4000)
    private String rules;

    protected Sport() {
    }

    public Sport(String name, Integer teamSize, String rules) {
        rename(name);
        updateRules(teamSize, rules);
    }

    /** R1 – know its team size. */
    public Integer getTeamSize() {
        return teamSize;
    }

    /** R2 – update its rules and team size. */
    public void updateRules(Integer teamSize, String rules) {
        if (teamSize == null || teamSize < 1 || teamSize > MAX_TEAM_SIZE) {
            throw DomainException.invalid("Team size must be between 1 and " + MAX_TEAM_SIZE + ".");
        }
        if (rules == null || rules.isBlank() || rules.length() > 4000) {
            throw DomainException.invalid("Sport rules are required (max 4000 characters).");
        }
        this.teamSize = teamSize;
        this.rules = rules.trim();
    }

    public void rename(String name) {
        if (name == null || name.isBlank() || name.trim().length() > 80) {
            throw DomainException.invalid("Sport name is required (max 80 characters).");
        }
        this.name = name.trim();
    }

    public Long getSportId() {
        return sportId;
    }

    public String getName() {
        return name;
    }

    public String getRules() {
        return rules;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Sport other)) return false;
        return sportId != null && sportId.equals(other.getSportId());
    }

    @Override
    public int hashCode() {
        return Sport.class.hashCode();
    }
}
