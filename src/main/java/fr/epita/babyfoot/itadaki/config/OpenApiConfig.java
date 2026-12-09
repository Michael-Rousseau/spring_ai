package fr.epita.babyfoot.itadaki.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

// Relative server URL: "Try it out" calls whatever host serves the page, and the exported spec has no port baked in.
@Configuration
@OpenAPIDefinition(servers = @Server(url = "/", description = "Serveur courant"), info = @Info(
        title = "Itadaki API",
        version = "v1",
        description = """
                POC d'application de nutrition (EPITA, équipe babyfoot).
                Téléversez la photo d'une assiette : l'IA (Mistral, via Spring AI) nomme le plat, liste les ingrédients
                et estime glucides, lipides et protéines. Les calories sont calculées par l'application
                (4 kcal/g de glucides et de protéines, 9 kcal/g de lipides).
                L'utilisateur peut demander une nouvelle analyse avec une indication, ou corriger les valeurs lui-même ;
                toutes les analyses sont conservées dans l'historique."""))
public class OpenApiConfig {
}
