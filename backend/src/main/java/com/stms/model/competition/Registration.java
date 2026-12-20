package com.stms.model.competition;

import com.stms.model.DomainException;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;

/**
 * Registration {abstract} – a registration to a tournament (CRC card "Registration").
 * Subclasses IndividualRegistration and TeamRegistration are stored in one table (single-table
 * inheritance, discriminator column {@code registration_type}).
 */
@Entity
@Table(name = "registrations")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "registration_type", length = 20)
public abstract class Registration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "registration_id")
    private Long registrationId;

    @Column(name = "registration_date", nullable = false)
    private LocalDate registrationDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RegistrationStatus status = RegistrationStatus.PENDING;

    /** Tournament receives 0..* Registration. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tournament_id", nullable = false)
    private Tournament tournament;

    protected Registration() {
    }

    protected Registration(Tournament tournament) {
        this.tournament = tournament;
        this.registrationDate = LocalDate.now();
    }

    /** R2 – approve itself (only a pending registration can be approved). */
    public void approve() {
        if (status != RegistrationStatus.PENDING) {
            throw DomainException.conflict("Only a pending registration can be approved.");
        }
        requireBeforeFixtures();
        status = RegistrationStatus.APPROVED;
        sendConfirmation();
    }

    /** R2 – reject itself (pending or approved, before fixtures are generated). */
    public void reject() {
        if (status != RegistrationStatus.PENDING && status != RegistrationStatus.APPROVED) {
            throw DomainException.conflict("Only a pending or approved registration can be rejected.");
        }
        requireBeforeFixtures();
        status = RegistrationStatus.REJECTED;
        sendConfirmation();
    }

    /** R2 – withdraw itself; allowed only while the registration period is open. */
    public void withdraw() {
        if (!isActive()) {
            throw DomainException.conflict("This registration is no longer active.");
        }
        if (!tournament.isRegistrationOpen()) {
            throw DomainException.conflict("The registration period has closed; the registration can no longer be withdrawn.");
        }
        status = RegistrationStatus.WITHDRAWN;
        sendConfirmation();
    }

    private void requireBeforeFixtures() {
        if (tournament.hasFixtures()) {
            throw DomainException.conflict("Fixtures have already been generated for this tournament.");
        }
        if (tournament.getStatus() == TournamentStatus.CANCELLED) {
            throw DomainException.conflict("The tournament has been cancelled.");
        }
    }

    /** R3 – send a registration confirmation {abstract}. */
    public abstract void sendConfirmation();

    /** Text used by the subclasses for their confirmation notification. */
    protected String confirmationText() {
        String what = switch (status) {
            case PENDING -> "Registration received";
            case APPROVED -> "Registration approved";
            case REJECTED -> "Registration rejected";
            case WITHDRAWN -> "Registration withdrawn";
        };
        return "Registration · " + what + " for \"" + tournament.getName() + "\".";
    }

    /** Pending and approved registrations occupy a place in the tournament. */
    public boolean isActive() {
        return status == RegistrationStatus.PENDING || status == RegistrationStatus.APPROVED;
    }

    public Long getRegistrationId() {
        return registrationId;
    }

    public LocalDate getRegistrationDate() {
        return registrationDate;
    }

    public RegistrationStatus getStatus() {
        return status;
    }

    public Tournament getTournament() {
        return tournament;
    }
}
