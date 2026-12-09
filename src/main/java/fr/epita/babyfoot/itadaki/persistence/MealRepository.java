package fr.epita.babyfoot.itadaki.persistence;

import fr.epita.babyfoot.itadaki.domain.Meal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Meals, with their photo and analyses (saved and deleted with the meal, by cascade).
 * Spring Data JPA generates the implementation; the inherited methods cover saving, paging and deleting.
 *
 * <p>The photo is loaded lazily, so lists of meals never read the image bytes. Analyses are also lazy and are
 * fetched in batches ({@code hibernate.default_batch_fetch_size}), not one query per meal.
 */
public interface MealRepository extends JpaRepository<Meal, Long> {

    /**
     * Loads a meal and its photo in a single query, for the cases that need the image: sending it to the model
     * again, or serving it.
     *
     * @return empty if no meal has this id
     */
    @Query("select m from Meal m join fetch m.photo where m.id = :id")
    Optional<Meal> findWithPhotoById(@Param("id") long id);

    /**
     * Meals eaten from {@code start} included to {@code end} excluded, oldest first. The excluded end lets
     * consecutive days be queried as {@code [day 00:00, next day 00:00)} without counting a meal twice.
     */
    @Query("select m from Meal m where m.eatenAt >= :start and m.eatenAt < :end order by m.eatenAt")
    List<Meal> findEatenBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
}
