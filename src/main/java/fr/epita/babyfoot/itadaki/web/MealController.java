package fr.epita.babyfoot.itadaki.web;

import fr.epita.babyfoot.itadaki.application.MealService;
import fr.epita.babyfoot.itadaki.application.PhotoData;
import fr.epita.babyfoot.itadaki.application.view.MealDetails;
import fr.epita.babyfoot.itadaki.application.view.MealSummary;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/meals")
@Tag(name = "Repas", description = "Analyse des photos d'assiette, corrections et historique")
public class MealController {

    private final MealService mealService;
    private final Clock clock;

    public MealController(MealService mealService, Clock clock) {
        this.mealService = mealService;
        this.clock = clock;
    }

    @Operation(summary = "Téléverser la photo d'une assiette et l'analyser",
            description = "L'IA nomme le plat, liste les ingrédients et estime les macronutriments ; "
                    + "les calories sont calculées à partir des macronutriments.")
    @ApiResponse(responseCode = "201", description = "Repas créé avec sa première analyse")
    @ApiResponse(responseCode = "415", description = "Photo absente ou format autre que JPEG/PNG",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "502", description = "Le modèle d'IA n'a pas répondu ou a répondu de façon invalide",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MealDetails> upload(
            @Parameter(description = "Photo de l'assiette (JPEG ou PNG, 20 Mo max)")
            @RequestPart("photo") MultipartFile photo,
            @Parameter(description = "Date et heure du repas (ISO 8601). Par défaut : maintenant.", example = "2026-12-08T12:30:00")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime eatenAt)
            throws IOException {
        LocalDateTime mealTime = eatenAt != null ? eatenAt : LocalDateTime.now(clock);
        MealDetails meal = mealService.analyzeNewMeal(new PhotoData(photo.getContentType(), photo.getBytes()), mealTime);
        return ResponseEntity.created(URI.create("/api/meals/" + meal.id())).body(meal);
    }

    @Operation(summary = "Historique des repas, du plus récent au plus ancien")
    @GetMapping
    public PagedModel<MealSummary> history(
            @ParameterObject @PageableDefault(size = 20, sort = "eatenAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return new PagedModel<>(mealService.history(pageable));
    }

    @Operation(summary = "Détail d'un repas avec toutes ses analyses")
    @ApiResponse(responseCode = "404", description = "Repas introuvable",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{id}")
    public MealDetails details(@PathVariable long id) {
        return mealService.details(id);
    }

    @Operation(summary = "Photo du repas")
    @ApiResponse(responseCode = "200", content = {
            @Content(mediaType = MediaType.IMAGE_JPEG_VALUE),
            @Content(mediaType = MediaType.IMAGE_PNG_VALUE)})
    @GetMapping("/{id}/photo")
    public ResponseEntity<byte[]> photo(@PathVariable long id) {
        PhotoData photo = mealService.photo(id);
        // A meal's photo never changes, so browsers can keep it.
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)))
                .body(photo.content());
    }

    @Operation(summary = "Signaler une erreur et relancer l'analyse avec une indication",
            description = "La photo, l'analyse actuelle et l'indication sont renvoyées au modèle. "
                    + "La nouvelle analyse devient l'analyse actuelle ; l'ancienne reste dans l'historique.")
    @ApiResponse(responseCode = "502", description = "Le modèle d'IA n'a pas répondu ou a répondu de façon invalide",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping("/{id}/reanalysis")
    public MealDetails reanalyze(@PathVariable long id, @Valid @RequestBody ReanalysisRequest request) {
        return mealService.reanalyze(id, request.hint());
    }

    @Operation(summary = "Corriger soi-même l'estimation",
            description = "Enregistre les valeurs saisies comme nouvelle analyse actuelle ; les calories sont recalculées.")
    @PostMapping("/{id}/corrections")
    public MealDetails correct(@PathVariable long id, @Valid @RequestBody CorrectionRequest request) {
        return mealService.correct(id, request.toCorrection());
    }

    @Operation(summary = "Supprimer un repas, sa photo et ses analyses")
    @ApiResponse(responseCode = "204", description = "Repas supprimé")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        mealService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
