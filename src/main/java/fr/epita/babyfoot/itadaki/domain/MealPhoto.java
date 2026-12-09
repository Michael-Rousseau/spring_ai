package fr.epita.babyfoot.itadaki.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;

// Kept apart from Meal so that listing meals never loads the image bytes.
@Entity
public class MealPhoto {

    @Id
    @GeneratedValue
    private Long id;

    @Column(nullable = false, length = 50)
    private String contentType;

    @Lob
    @Column(nullable = false)
    private byte[] content;

    protected MealPhoto() {
    }

    public MealPhoto(String contentType, byte[] content) {
        this.contentType = contentType;
        this.content = content;
    }

    public String contentType() {
        return contentType;
    }

    public byte[] content() {
        return content;
    }
}
