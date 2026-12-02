package com.learningenglish.authoring;

import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class LearningMediaController {
    private final AuthoringService service;
    public LearningMediaController(AuthoringService service) { this.service=service; }
    @GetMapping(value="/api/learning/media/{id}",produces="audio/wav")
    public ResponseEntity<byte[]> audio(@PathVariable UUID id) { return AdminContentController.binary(service.publishedAudio(id)); }
}
