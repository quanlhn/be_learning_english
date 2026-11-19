package com.learningenglish.reference;

import java.net.URI;

import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("reference & !prod")
@RequestMapping("/api/reference/items")
public class ReferenceItemController {

    private final ReferenceItemService service;

    public ReferenceItemController(ReferenceItemService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ReferenceItemResponse> create(@Valid @RequestBody ReferenceItemRequest request) {
        ReferenceItemResponse response = service.create(request);
        return ResponseEntity.created(URI.create("/api/reference/items/" + response.id())).body(response);
    }

    @GetMapping("/{id}")
    public ReferenceItemResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }
}
