package com.medihome.storage;

import com.medihome.config.AppProperties;
import com.medihome.exception.BadRequestException;
import com.medihome.exception.ResourceNotFoundException;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;

@Service
public class FileStorageService {

    private final Path uploadsDir;
    private final Path prescriptionsDir;

    public FileStorageService(AppProperties properties) {
        this.uploadsDir = Paths.get(properties.getStorage().getUploadsDir()).toAbsolutePath().normalize();
        this.prescriptionsDir = Paths.get(properties.getStorage().getPrescriptionsDir()).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(uploadsDir);
            Files.createDirectories(prescriptionsDir);
        } catch (IOException e) {
            throw new IllegalStateException("Could not initialize storage directories", e);
        }
    }

    public String storeUpload(MultipartFile file) {
        String safeName = sanitizeFilename(file.getOriginalFilename());
        String finalName = Instant.now().getEpochSecond() + "_" + safeName;
        storeFile(file, uploadsDir, finalName);
        return "/api/files/uploads/" + finalName;
    }

    public String storePrescription(MultipartFile file) {
        String safeName = sanitizeFilename(file.getOriginalFilename());
        String finalName = Instant.now().getEpochSecond() + "_" + safeName;
        storeFile(file, prescriptionsDir, finalName);
        return "/api/files/prescriptions/" + finalName;
    }

    public Resource loadUpload(String filename) {
        return loadFromDir(uploadsDir, filename);
    }

    public Resource loadPrescription(String filename) {
        return loadFromDir(prescriptionsDir, filename);
    }

    private void storeFile(MultipartFile file, Path baseDir, String filename) {
        try {
            Path target = baseDir.resolve(filename).normalize();
            if (!target.startsWith(baseDir)) {
                throw new BadRequestException("Invalid file path");
            }
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new BadRequestException("Failed to store file: " + e.getMessage());
        }
    }

    private Resource loadFromDir(Path baseDir, String filename) {
        try {
            Path filePath = baseDir.resolve(filename).normalize();
            if (!filePath.startsWith(baseDir)) {
                throw new BadRequestException("Invalid file path");
            }
            Resource resource = new UrlResource(filePath.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ResourceNotFoundException("File not found");
            }
            return resource;
        } catch (MalformedURLException e) {
            throw new ResourceNotFoundException("File not found");
        }
    }

    private String sanitizeFilename(String original) {
        if (original == null || original.isBlank()) {
            return "file";
        }
        String base = Paths.get(original).getFileName().toString();
        return base.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
