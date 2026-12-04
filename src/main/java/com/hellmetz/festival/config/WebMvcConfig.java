package com.hellmetz.festival.config;

import com.hellmetz.festival.model.Edition;
import com.hellmetz.festival.model.Scene;
import com.hellmetz.festival.model.Style;
import com.hellmetz.festival.service.EditionService;
import com.hellmetz.festival.service.SceneService;
import com.hellmetz.festival.service.StyleService;
import org.springframework.core.convert.converter.Converter;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Convertit les identifiants (String issus des <select>) en entites JPA,
 * pour que le binding des formulaires sur les champs @ManyToOne fonctionne
 * (ex: th:field="*{scene}" avec des <option th:value="${s.id}">).
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final StorageProperties storageProperties;
    private final StyleService styleService;
    private final SceneService sceneService;
    private final EditionService editionService;

    public WebMvcConfig(StorageProperties storageProperties,
                        StyleService styleService,
                        SceneService sceneService,
                        EditionService editionService) {
        this.storageProperties = storageProperties;
        this.styleService = styleService;
        this.sceneService = sceneService;
        this.editionService = editionService;
    }


    @Override
    public void addResourceHandlers(@NonNull ResourceHandlerRegistry registry) {
        // Logo de base livré dans classpath:/assets/
        registry.addResourceHandler("/assets/**")
                .addResourceLocations("classpath:/assets/");

        //chemin du dossier d'upload
        Path rootUploadDir = Paths.get(storageProperties.getLocation()).toAbsolutePath().normalize();

        // expose tout le dossier uploads/
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(rootUploadDir.toUri().toString() + "/");
    }




    @Override
    public void addFormatters(@NonNull FormatterRegistry registry) {
        registry.addConverter(new Converter<String, Style>() {
            @Override
            public Style convert(@NonNull String id) {
                if (id.isBlank()) return null;
                return styleService.findById(Long.valueOf(id));
            }
        });
        registry.addConverter(new Converter<String, Scene>() {
            @Override
            public Scene convert(@NonNull String id) {
                if (id.isBlank()) return null;
                try {
                    return sceneService.findById(Long.valueOf(id));
                } catch (RuntimeException e) {
                    // Id invalide ou scène introuvable : traité comme « aucune scène »
                    // -> ConcertService.validerScene renvoie « Une scène est obligatoire. »
                    return null;
                }
            }
        });
        registry.addConverter(new Converter<String, Edition>() {
            @Override
            public Edition convert(@NonNull String id) {
                if (id.isBlank()) return null;
                return editionService.findById(Long.valueOf(id));
            }
        });
    }
}
