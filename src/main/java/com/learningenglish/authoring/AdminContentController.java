package com.learningenglish.authoring;

import java.security.Principal;
import java.util.*;
import com.learningenglish.account.*;
import com.learningenglish.vocabulary.VocabularyLookupService;
import com.learningenglish.authoring.AuthoringDtos.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController @RequestMapping("/api/admin")
public class AdminContentController {
    private final AuthoringService service;
    private final AccountService accounts;
    private final QuestionTemplates templates;
    private final VocabularyLookupService vocabulary;
    private final BulkReviewService bulk;
    public AdminContentController(AuthoringService service,AccountService accounts,QuestionTemplates templates,VocabularyLookupService vocabulary,BulkReviewService bulk) { this.bulk=bulk;this.service=service;this.accounts=accounts;this.templates=templates;this.vocabulary=vocabulary; }
    @GetMapping("/question-templates") public List<Template> templates(Principal p) { accounts.requireAdmin(actor(p));return templates.all(); }
    @GetMapping("/vocabulary") public List<VocabularyLookupService.Word> search(Principal p,@RequestParam @Size(min=1,max=80) String q,
            @RequestParam(required=false) EnglishLevel level,@RequestParam(defaultValue="0") @Min(0) @Max(10000) int page) { accounts.requireAdmin(actor(p));return vocabulary.search(q,level,page); }
    @GetMapping("/vocabulary/{id}/alternatives") public List<VocabularyLookupService.Word> alternatives(Principal p,@PathVariable UUID id) { accounts.requireAdmin(actor(p));return vocabulary.alternatives(id); }
    @GetMapping("/questions") public DraftPage questions(Principal p,@RequestParam(required=false) StudyArea area,@RequestParam(required=false) EnglishLevel level,
            @RequestParam(required=false) Status status,@RequestParam(required=false) @Size(max=80) String q,
            @RequestParam(defaultValue="0") @Min(0) @Max(100000) int page,@RequestParam(defaultValue="20") @Min(1) @Max(50) int size) { return service.questions(actor(p),area,level,status,q,page,size); }
    @PostMapping("/questions") @ResponseStatus(HttpStatus.CREATED) public Draft create(Principal p,@Valid @RequestBody QuestionInput input) { return service.create(actor(p),input); }
    @GetMapping("/questions/ids") public List<UUID> questionIds(Principal p,@RequestParam(required=false) StudyArea area,@RequestParam(required=false) EnglishLevel level,
            @RequestParam(required=false) Status status,@RequestParam(required=false) @Size(max=80) String q) { return service.questionIds(actor(p),area,level,status,q); }
    @PostMapping("/questions/bulk-approve") public BulkResult approveAll(Principal p,@Valid @RequestBody BulkRequest request) { return bulk.approveQuestions(actor(p),request.ids()); }
    @GetMapping("/lessons/ids") public List<UUID> lessonIds(Principal p,@RequestParam(required=false) StudyArea area,@RequestParam(required=false) EnglishLevel level,
            @RequestParam(required=false) @Pattern(regexp="DRAFT|PUBLISHED") String status) { return service.lessonIds(actor(p),area,level,status); }
    @PostMapping("/lessons/bulk-publish") public BulkResult publishAll(Principal p,@Valid @RequestBody BulkRequest request) { return bulk.publishLessons(actor(p),request.ids()); }
    @GetMapping("/content-sources") public SourcePage sources(Principal p,@RequestParam(required=false) @Pattern(regexp="WORD|AUDIO|TEXT") String kind,@RequestParam(required=false) @Size(max=80) String q,
            @RequestParam(defaultValue="0") @Min(0) @Max(100000) int page,@RequestParam(defaultValue="20") @Min(1) @Max(50) int size) { return service.sources(actor(p),kind,q,page,size); }
    @GetMapping("/questions/{id}") public Draft question(Principal p,@PathVariable UUID id) { return service.question(actor(p),id); }
    @PutMapping("/questions/{id}") public Draft update(Principal p,@PathVariable UUID id,@Valid @RequestBody SaveQuestion request) { return service.update(actor(p),id,request); }
    @PostMapping("/questions/{id}/submit") public Draft submit(Principal p,@PathVariable UUID id,@Valid @RequestBody Review request) { return service.submit(actor(p),id,request); }
    @PostMapping("/questions/{id}/approve") public Draft approve(Principal p,@PathVariable UUID id,@Valid @RequestBody Review request) { return service.approve(actor(p),id,request); }
    @PostMapping("/questions/{id}/reject") public Draft reject(Principal p,@PathVariable UUID id,@Valid @RequestBody Review request) { return service.reject(actor(p),id,request); }
    @PostMapping("/questions/{id}/copy") @ResponseStatus(HttpStatus.CREATED) public Draft copy(Principal p,@PathVariable UUID id,@RequestBody Copy request) { return service.copy(actor(p),id,request.revision()); }
    @GetMapping("/questions/{id}/events") public List<Event> events(Principal p,@PathVariable UUID id) { return service.events(actor(p),id); }
    @PostMapping("/questions/preview") public Preview preview(Principal p,@Valid @RequestBody PreviewRequest request) { return service.preview(actor(p),request); }
    @PostMapping(value="/media",consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @ResponseStatus(HttpStatus.CREATED)
    public Media upload(Principal p,@RequestParam @Size(max=160) String title,@RequestParam @Size(max=2000) String sourceCredit,@RequestPart MultipartFile audio) throws java.io.IOException {
        return service.upload(actor(p),title,sourceCredit,audio.getBytes());
    }
    @GetMapping("/media/{id}") public Media media(Principal p,@PathVariable UUID id) { return service.media(actor(p),id); }
    @GetMapping(value="/media/{id}/audio",produces="audio/wav") public ResponseEntity<byte[]> audio(Principal p,@PathVariable UUID id) { return binary(service.adminAudio(actor(p),id)); }
    @GetMapping("/lessons") public LessonPage lessons(Principal p,@RequestParam(required=false) StudyArea area,@RequestParam(required=false) EnglishLevel level,
            @RequestParam(required=false) @Pattern(regexp="DRAFT|PUBLISHED") String status,@RequestParam(defaultValue="0") @Min(0) @Max(100000) int page,@RequestParam(defaultValue="20") @Min(1) @Max(50) int size) { return service.lessons(actor(p),area,level,status,page,size); }
    @GetMapping("/lessons/{id}") public Lesson lesson(Principal p,@PathVariable UUID id) { return service.lesson(actor(p),id); }
    @PostMapping("/lessons") @ResponseStatus(HttpStatus.CREATED) public Lesson createLesson(Principal p,@Valid @RequestBody SaveLesson request) { return service.saveLesson(actor(p),null,request); }
    @PutMapping("/lessons/{id}") public Lesson editLesson(Principal p,@PathVariable UUID id,@Valid @RequestBody SaveLesson request) { return service.saveLesson(actor(p),id,request); }
    @PostMapping("/lessons/{id}/publish") public Lesson publish(Principal p,@PathVariable UUID id,@Valid @RequestBody Review request) { return service.publishLesson(actor(p),id,request); }
    private UUID actor(Principal p) { return UUID.fromString(p.getName()); }
    static ResponseEntity<byte[]> binary(byte[] bytes) { return ResponseEntity.ok().contentType(MediaType.parseMediaType("audio/wav")).contentLength(bytes.length).cacheControl(CacheControl.noStore()).header("X-Content-Type-Options","nosniff").body(bytes); }
}
