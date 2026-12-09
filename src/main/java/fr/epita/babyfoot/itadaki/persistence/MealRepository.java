package fr.epita.babyfoot.itadaki.persistence;

import fr.epita.babyfoot.itadaki.domain.Meal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MealRepository extends JpaRepository<Meal, Long> {

    @Query("select m from Meal m join fetch m.photo where m.id = :id")
    Optional<Meal> findWithPhotoById(@Param("id") long id);

    @Query("select m from Meal m where m.eatenAt >= :start and m.eatenAt < :end order by m.eatenAt")
    List<Meal> findEatenBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
}
