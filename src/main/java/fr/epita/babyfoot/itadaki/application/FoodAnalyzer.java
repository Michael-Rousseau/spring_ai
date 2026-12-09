package fr.epita.babyfoot.itadaki.application;

import fr.epita.babyfoot.itadaki.domain.FoodEstimate;

public interface FoodAnalyzer {

    FoodEstimate analyze(PhotoData photo);

    FoodEstimate reanalyze(PhotoData photo, FoodEstimate previous, String userHint);
}
