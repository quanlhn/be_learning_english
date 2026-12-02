package com.learningenglish.shadowing;

import java.io.IOException;
import java.security.Principal;
import java.util.*;
import com.learningenglish.shadowing.ShadowingDtos.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/shadowing")
@SecurityRequirement(name="bearerAuth")
public class ShadowingController {
    private final ShadowingService service;
    public ShadowingController(ShadowingService service) { this.service=service; }
    @GetMapping("/attempts/{attemptId}/questions/{position}")
    public Exercise exercise(Principal p,@PathVariable @Min(1) long attemptId,@PathVariable @Min(1) int position) {
        return service.exercise(owner(p),attemptId,position);
    }
    @GetMapping(value="/exercises/{id}/audio",produces="audio/wav")
    public ResponseEntity<byte[]> model(@PathVariable UUID id) { return audio(service.modelAudio(id)); }
    @PostMapping(value="/takes",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Take upload(Principal p,@RequestParam @Min(1) long attemptId,@RequestParam @Min(1) int position,
            @RequestParam UUID segmentId,@RequestParam UUID requestId,@RequestParam Mode mode,
            @RequestParam double playbackRate,@RequestPart MultipartFile audio) throws IOException {
        return service.upload(owner(p),attemptId,position,segmentId,requestId,mode,playbackRate,audio.getBytes());
    }
    @GetMapping("/takes")
    public TakePage takes(Principal p,@RequestParam(required=false) Long attemptId,
            @RequestParam(defaultValue="0") @Min(0) @Max(100000) int page,
            @RequestParam(defaultValue="20") @Min(1) @Max(50) int size) { return service.takes(owner(p),attemptId,page,size); }
    @GetMapping("/takes/{id}")
    public Take take(Principal p,@PathVariable UUID id) { return service.take(owner(p),id); }
    @GetMapping(value="/takes/{id}/audio",produces="audio/wav")
    public ResponseEntity<byte[]> recording(Principal p,@PathVariable UUID id) { return audio(service.recording(owner(p),id)); }
    @DeleteMapping("/takes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Principal p,@PathVariable UUID id) { service.delete(owner(p),id); }
    @PostMapping("/takes/{id}/assessments")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Assessment assess(Principal p,@PathVariable UUID id) { return service.assess(owner(p),id); }
    @GetMapping("/assessments/{id}")
    public Assessment assessment(Principal p,@PathVariable UUID id) { return service.assessment(owner(p),id); }
    private static UUID owner(Principal p) { return UUID.fromString(p.getName()); }
    private static ResponseEntity<byte[]> audio(byte[] bytes) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("audio/wav")).contentLength(bytes.length)
                .cacheControl(CacheControl.noStore()).header("X-Content-Type-Options","nosniff").body(bytes);
    }
}
