package com.hellmetz.festival.service.impl;

import com.hellmetz.festival.config.StorageProperties;
import com.hellmetz.festival.service.StorageService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageServiceImpl implements StorageService {

    private static final String UTILISATEUR_DIR = "utilisateur_image";
    private static final long MAX_AVATAR_SIZE = 2 * 1024 * 1024; // 2 Mo
    private static final Set<String> ALLOWED_AVATAR_MIME_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp"
    );
    private static final Set<String> ALLOWED_AVATAR_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "webp"
    );

    private final Path rootLocation;

    public FileStorageServiceImpl(StorageProperties properties) {
        String location = (properties != null && properties.getLocation() != null && !properties.getLocation().isBlank())
                ? properties.getLocation()
                : "uploads";
        this.rootLocation = Paths.get(location).toAbsolutePath().normalize();
    }

    @Override
    public String store(MultipartFile file, String subDirectory) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Impossible d'enregistrer un fichier vide.");
        }

        try {
            Path targetDir = (subDirectory != null && !subDirectory.isBlank())
                    ? this.rootLocation.resolve(subDirectory).normalize()
                    : this.rootLocation;

            if (!targetDir.startsWith(this.rootLocation)) {
                throw new SecurityException("Chemin de stockage non autorisé.");
            }

            Files.createDirectories(targetDir);

            String originalFilename = StringUtils.cleanPath(
                    file.getOriginalFilename() != null ? file.getOriginalFilename() : ""
            );
            String extension = extractExtension(originalFilename);
            String uniqueFilename = extension.isEmpty()
                    ? UUID.randomUUID().toString()
                    : UUID.randomUUID() + "." + extension;

            Path destinationFile = targetDir.resolve(uniqueFilename).normalize();
            if (!destinationFile.startsWith(targetDir)) {
                throw new SecurityException("Chemin de destination invalide.");
            }

            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, destinationFile, StandardCopyOption.REPLACE_EXISTING);
            }

            return uniqueFilename;
        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de l'enregistrement du fichier.", e);
        }
    }

    @Override
    public String storeUtilisateurImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Aucun fichier sélectionné.");
        }
        if (file.getSize() > MAX_AVATAR_SIZE) {
            throw new IllegalArgumentException("La photo de profil ne doit pas dépasser 2 Mo.");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_AVATAR_MIME_TYPES.contains(contentType.toLowerCase())) {
            throw new IllegalArgumentException("Format non autorisé. Seuls les fichiers JPG, PNG et WebP sont acceptés.");
        }

        String originalFilename = StringUtils.cleanPath(
                file.getOriginalFilename() != null ? file.getOriginalFilename() : ""
        );
        String extension = extractExtension(originalFilename);
        if (!ALLOWED_AVATAR_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("Extension de fichier invalide (.jpg, .png ou .webp requis).");
        }

        if (!"webp".equals(extension)) {
            try (InputStream is = file.getInputStream()) {
                BufferedImage image = ImageIO.read(is);
                if (image == null) {
                    throw new IllegalArgumentException("Le fichier envoyé n'est pas une image valide.");
                }
            } catch (IOException e) {
                throw new IllegalArgumentException("Impossible de lire le fichier image.", e);
            }
        }

        return store(file, UTILISATEUR_DIR);
    }

    @Override
    public void delete(String filename, String subDirectory) {
        if (filename == null || filename.isBlank()) {
            return;
        }

        try {
            Path targetDir = (subDirectory != null && !subDirectory.isBlank())
                    ? this.rootLocation.resolve(subDirectory).normalize()
                    : this.rootLocation;

            Path filePath = targetDir.resolve(filename).normalize();
            if (filePath.startsWith(targetDir)) {
                Files.deleteIfExists(filePath);
            }
        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de la suppression du fichier : " + filename, e);
        }
    }

    private String extractExtension(String filename) {
        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == filename.length() - 1) {
            return "";
        }
        return filename.substring(dotIndex + 1).toLowerCase();
    }
}