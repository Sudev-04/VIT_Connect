package com.vitconnect.user;

import java.util.Locale;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A skill tag such as "react" or "spring boot". Names are stored normalised (trimmed, lowercase). */
@Entity
@Table(name = "skills")
public class Skill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    protected Skill() {
        // for JPA
    }

    public Skill(String name) {
        this.name = normalize(name);
    }

    public static String normalize(String raw) {
        return raw == null ? null : raw.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    public Long getId() { return id; }
    public String getName() { return name; }

    /** Equality by name (the natural, unique key), so a Set<Skill> never holds duplicates. */
    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof Skill other && Objects.equals(name, other.name));
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(name);
    }
}
