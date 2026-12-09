package fr.epita.babyfoot.itadaki.web;

import fr.epita.babyfoot.itadaki.application.FoodAnalysisException;
import fr.epita.babyfoot.itadaki.application.InvalidDateRangeException;
import fr.epita.babyfoot.itadaki.application.MealNotFoundException;
import fr.epita.babyfoot.itadaki.application.UnsupportedPhotoException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

// Extends Spring's handler so framework errors (validation, missing part, upload too large)
// come back as the same RFC 9457 problem JSON as ours.
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(MealNotFoundException.class)
    public ProblemDetail handleMealNotFound(MealNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "Repas introuvable", e.getMessage());
    }

    @ExceptionHandler(UnsupportedPhotoException.class)
    public ProblemDetail handleUnsupportedPhoto(UnsupportedPhotoException e) {
        return problem(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Photo non supportée", e.getMessage());
    }

    @ExceptionHandler(InvalidDateRangeException.class)
    public ProblemDetail handleInvalidDateRange(InvalidDateRangeException e) {
        return problem(HttpStatus.BAD_REQUEST, "Période invalide", e.getMessage());
    }

    @ExceptionHandler(PropertyReferenceException.class)
    public ProblemDetail handleUnknownSortProperty(PropertyReferenceException e) {
        return problem(HttpStatus.BAD_REQUEST, "Tri invalide", e.getMessage());
    }

    @ExceptionHandler(FoodAnalysisException.class)
    public ProblemDetail handleFoodAnalysisFailure(FoodAnalysisException e) {
        log.warn("Food analysis failed", e);
        return problem(HttpStatus.BAD_GATEWAY, "Analyse IA indisponible", e.getMessage());
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
