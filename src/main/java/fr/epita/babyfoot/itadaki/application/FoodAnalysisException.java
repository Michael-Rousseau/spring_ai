package fr.epita.babyfoot.itadaki.application;

public class FoodAnalysisException extends RuntimeException {

    public FoodAnalysisException(String message) {
        super(message);
    }

    public FoodAnalysisException(String message, Throwable cause) {
        super(message, cause);
    }
}
