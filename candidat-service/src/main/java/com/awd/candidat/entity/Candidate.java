package com.awd.candidat.entity;

import jakarta.persistence.*;

import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "candidate")
public class Candidate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String firstname;

    @Column(nullable = false)
    private String lastname;

    @Column(nullable = false, unique = true)
    private String email;

    /**
     * Owning side of the one-to-one relationship: candidate.address_id -> address.id.
     * Saving or deleting a candidate also saves or deletes its address.
     * Unlinking an address from a candidate keeps the address in the database.
     */
    @OneToOne(cascade = CascadeType.ALL)
    @JoinColumn(name = "address_id", referencedColumnName = "id", unique = true)
    private Address address;

    /**
     * Identifiants des jobs favoris (Workshop OpenFeign).
     * {@code @ElementCollection} : valeurs simples stockées dans une table séparée
     * candidate_favorite_jobs (candidate_id, job_id). Aucun objet Job n'est persisté ici :
     * les détails sont relus dans le microservice job via Feign. Le Set évite les doublons.
     */
    @ElementCollection
    @CollectionTable(name = "candidate_favorite_jobs", joinColumns = @JoinColumn(name = "candidate_id"))
    @Column(name = "job_id")
    private Set<Long> favoriteJobs = new HashSet<>();

    public Candidate() {
    }

    public Candidate(String firstname, String lastname, String email) {
        this.firstname = firstname;
        this.lastname = lastname;
        this.email = email;
    }

    /** Keeps both sides of the relationship in sync. */
    public void setAddress(Address address) {
        if (this.address != null) {
            this.address.setCandidate(null);
        }
        this.address = address;
        if (address != null) {
            address.setCandidate(this);
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getFirstname() { return firstname; }
    public void setFirstname(String firstname) { this.firstname = firstname; }

    public String getLastname() { return lastname; }
    public void setLastname(String lastname) { this.lastname = lastname; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public Address getAddress() { return address; }

    public Set<Long> getFavoriteJobs() { return favoriteJobs; }
    public void setFavoriteJobs(Set<Long> favoriteJobs) { this.favoriteJobs = favoriteJobs; }
}
