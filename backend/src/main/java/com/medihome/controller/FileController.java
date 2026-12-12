package com.medihome.controller;

import com.medihome.storage.FileStorageService;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.file.Files;

@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileStorageService storageService;

    public FileController(FileStorageService storageService) {
        this.storageService = storageService;
    }

    @GetMapping("/uploads/{filename:.+}")
    public ResponseEntity<Resource> serveUpload(@PathVariable String filename) {
        Resource file = storageService.loadUpload(filename);
        return buildFileResponse(file);
    }

    @GetMapping("/prescriptions/{filename:.+}")
    public ResponseEntity<Resource> servePrescription(@PathVariable String filename) {
        Resource file = storageService.loadPrescription(filename);
        return buildFileResponse(file);
    }

    private ResponseEntity<Resource> buildFileResponse(Resource resource) {
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        try {
            String probed = Files.probeContentType(resource.getFile().toPath());
            if (probed != null) {
                mediaType = MediaType.parseMediaType(probed);
            }
        } catch (IOException ignored) {}

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + resource.getFilename() + "\"")
                .contentType(mediaType)
                .body(resource);
    }
}
