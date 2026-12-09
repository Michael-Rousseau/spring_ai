package fr.epita.babyfoot.itadaki.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
public class Meal {

    @Id
    @GeneratedValue
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false, cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "photo_id", nullable = false)
    private MealPhoto photo;

    @Column(nullable = false)
    private LocalDateTime eatenAt;

    // Every analysis is kept, oldest first: the latest one is what the user currently sees.
    @OneToMany(mappedBy = "meal", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Analysis> analyses = new ArrayList<>();

    protected Meal() {
    }

    public Meal(MealPhoto photo, LocalDateTime eatenAt) {
        this.photo = photo;
        this.eatenAt = eatenAt;
    }

    public Analysis recordAnalysis(AnalysisSource source, FoodEstimate estimate, String userHint, Instant at) {
        Analysis analysis = new Analysis(this, source, estimate, userHint, at);
        analyses.add(analysis);
        return analysis;
    }

    public Analysis currentAnalysis() {
        if (analyses.isEmpty()) {
            throw new IllegalStateException("meal " + id + " has no analysis");
        }
        return analyses.getLast();
    }

    public Long id() {
        return id;
    }

    public MealPhoto photo() {
        return photo;
    }

    public LocalDateTime eatenAt() {
        return eatenAt;
    }

    public List<Analysis> analyses() {
        return List.copyOf(analyses);
    }
}
