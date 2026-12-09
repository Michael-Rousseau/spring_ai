package fr.epita.babyfoot.itadaki.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
public class Analysis {

    @Id
    @GeneratedValue
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Meal meal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AnalysisSource source;

    @Column(nullable = false)
    private String dishName;

    @ElementCollection
    @CollectionTable(name = "analysis_ingredient", joinColumns = @JoinColumn(name = "analysis_id"))
    @OrderColumn(name = "ingredient_order")
    private List<Ingredient> ingredients = new ArrayList<>();

    @Embedded
    private Macros macros;

    @Column(nullable = false)
    private int kilocalories;

    @Column(length = 1000)
    private String userHint;

    @Column(nullable = false)
    private Instant createdAt;

    protected Analysis() {
    }

    Analysis(Meal meal, AnalysisSource source, FoodEstimate estimate, String userHint, Instant createdAt) {
        this.meal = meal;
        this.source = source;
        this.dishName = estimate.dishName();
        this.ingredients = new ArrayList<>(estimate.ingredients());
        this.macros = estimate.macros();
        this.kilocalories = estimate.macros().kilocalories();
        this.userHint = userHint;
        this.createdAt = createdAt;
    }

    public FoodEstimate estimate() {
        return new FoodEstimate(dishName, ingredients, macros);
    }

    public Long id() {
        return id;
    }

    public AnalysisSource source() {
        return source;
    }

    public String dishName() {
        return dishName;
    }

    public List<Ingredient> ingredients() {
        return List.copyOf(ingredients);
    }

    public Macros macros() {
        return macros;
    }

    public int kilocalories() {
        return kilocalories;
    }

    public String userHint() {
        return userHint;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
