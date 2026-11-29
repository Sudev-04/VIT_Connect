package com.vitconnect.post;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Set;

import com.vitconnect.user.Skill;
import com.vitconnect.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/** A feed post (table "posts", see V3__posts_likes_comments.sql). */
@Entity
@Table(name = "posts")
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id")
    private User author;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PostType type;

    @Column(nullable = false)
    private String content;

    private String title;

    @Column(name = "event_name")
    private String eventName;

    @Column(name = "team_size_needed")
    private Integer teamSizeNeeded;

    @Enumerated(EnumType.STRING)
    @Column(name = "team_status")
    private TeamStatus teamStatus;

    @ManyToMany
    @JoinTable(name = "post_skills",
            joinColumns = @JoinColumn(name = "post_id"),
            inverseJoinColumns = @JoinColumn(name = "skill_id"))
    private Set<Skill> skills = new HashSet<>();

    /** Only changed by atomic UPDATE queries in PostRepository, never through this field. */
    @Column(name = "like_count", nullable = false, insertable = false, updatable = false)
    private int likeCount;

    @Column(name = "comment_count", nullable = false, insertable = false, updatable = false)
    private int commentCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Post() {
        // for JPA
    }

    public Post(User author, PostType type, String content) {
        this.author = author;
        this.type = type;
        this.content = content;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public boolean isTeamRequest() {
        return type == PostType.TEAM_REQUEST;
    }

    public Long getId() { return id; }
    public User getAuthor() { return author; }
    public PostType getType() { return type; }
    public String getContent() { return content; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getEventName() { return eventName; }
    public void setEventName(String eventName) { this.eventName = eventName; }
    public Integer getTeamSizeNeeded() { return teamSizeNeeded; }
    public void setTeamSizeNeeded(Integer teamSizeNeeded) { this.teamSizeNeeded = teamSizeNeeded; }
    public TeamStatus getTeamStatus() { return teamStatus; }
    public void setTeamStatus(TeamStatus teamStatus) { this.teamStatus = teamStatus; }
    public Set<Skill> getSkills() { return skills; }
    public void setSkills(Set<Skill> skills) { this.skills = skills; }
    public int getLikeCount() { return likeCount; }
    public int getCommentCount() { return commentCount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
