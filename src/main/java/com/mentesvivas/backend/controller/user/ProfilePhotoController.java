package com.mentesvivas.backend.controller.user;

import com.mentesvivas.backend.dto.user.ProfileResponse;
import com.mentesvivas.backend.service.user.photo.ProfilePhotoService;
import com.mentesvivas.backend.service.user.photo.ProfilePhotoStore.StoredPhoto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;

@RestController
@RequestMapping("/api/users/me/photo")
@RequiredArgsConstructor
public class ProfilePhotoController {

    private final ProfilePhotoService service;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProfileResponse upload(@RequestPart("file") MultipartFile file) {
        try {
            return service.upload(file.getBytes());
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @GetMapping
    public ResponseEntity<byte[]> download() {
        StoredPhoto photo = service.find();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.contentType()))
                .header("X-Content-Type-Options", "nosniff")
                .body(photo.content());
    }

    @DeleteMapping
    public ProfileResponse remove() {
        return service.remove();
    }
}
