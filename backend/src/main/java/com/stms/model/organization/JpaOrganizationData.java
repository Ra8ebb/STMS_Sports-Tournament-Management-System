package com.stms.model.organization;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/** OrganizationModel's implementation of {@link OrganizationData} (persistence through JPA). */
@Component
class JpaOrganizationData implements OrganizationData {

    @PersistenceContext
    private EntityManager em;

    private <T> T save(T entity, Object id) {
        T saved;
        if (em.contains(entity)) {
            saved = entity;          // managed: new children are persisted by cascade on flush
        } else if (id == null) {
            em.persist(entity);
            saved = entity;
        } else {
            saved = em.merge(entity); // detached copy
        }
        em.flush();
        return saved;
    }

    @Override
    public University saveUniversity(University university) {
        return save(university, university.getUniversityId());
    }

    @Override
    public Optional<University> findUniversity(Long id) {
        return id == null ? Optional.empty() : Optional.ofNullable(em.find(University.class, id));
    }

    @Override
    public boolean universityNameExists(String name) {
        return !em.createQuery("select u.universityId from University u where lower(u.name) = :n", Long.class)
                .setParameter("n", name == null ? "" : name.trim().toLowerCase()).getResultList().isEmpty();
    }

    @Override
    public List<University> findAllUniversities() {
        return em.createQuery("select u from University u order by u.name", University.class).getResultList();
    }

    @Override
    public void deleteUniversity(University university) {
        em.remove(university);
    }

    @Override
    public Optional<Faculty> findFaculty(Long id) {
        return id == null ? Optional.empty() : Optional.ofNullable(em.find(Faculty.class, id));
    }

    @Override
    public Sport saveSport(Sport sport) {
        return save(sport, sport.getSportId());
    }

    @Override
    public Optional<Sport> findSport(Long id) {
        return id == null ? Optional.empty() : Optional.ofNullable(em.find(Sport.class, id));
    }

    @Override
    public Optional<Sport> findSportByName(String name) {
        return em.createQuery("select s from Sport s where lower(s.name) = :n", Sport.class)
                .setParameter("n", name == null ? "" : name.trim().toLowerCase()).getResultStream().findFirst();
    }

    @Override
    public List<Sport> findAllSports() {
        return em.createQuery("select s from Sport s order by s.name", Sport.class).getResultList();
    }

    @Override
    public void deleteSport(Sport sport) {
        em.remove(sport);
    }

    @Override
    public Venue saveVenue(Venue venue) {
        return save(venue, venue.getVenueId());
    }

    @Override
    public Optional<Venue> findVenue(Long id) {
        return id == null ? Optional.empty() : Optional.ofNullable(em.find(Venue.class, id));
    }

    @Override
    public Optional<Venue> findVenueForUpdate(Long id) {
        return id == null ? Optional.empty()
                : Optional.ofNullable(em.find(Venue.class, id, LockModeType.PESSIMISTIC_WRITE));
    }

    @Override
    public List<Venue> findAllVenues() {
        return em.createQuery("select v from Venue v order by v.name", Venue.class).getResultList();
    }

    @Override
    public void deleteVenue(Venue venue) {
        em.remove(venue);
    }
}
