package com.learningenglish.reference;

import com.learningenglish.shared.error.ResourceNotFoundException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("reference & !prod")
@Transactional(readOnly = true)
public class ReferenceItemService {

    private final ReferenceItemRepository repository;
    private final ReferenceItemMapper mapper;

    public ReferenceItemService(ReferenceItemRepository repository, ReferenceItemMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Transactional
    public ReferenceItemResponse create(ReferenceItemRequest request) {
        return mapper.toResponse(repository.save(mapper.toEntity(request)));
    }

    public ReferenceItemResponse findById(Long id) {
        return repository.findById(id).map(mapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Reference item not found."));
    }
}
