package com.learningenglish.reference;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("reference & !prod")
public class ReferenceItemMapper {

    public ReferenceItem toEntity(ReferenceItemRequest request) {
        return new ReferenceItem(request.name().strip());
    }

    public ReferenceItemResponse toResponse(ReferenceItem item) {
        return new ReferenceItemResponse(item.getId(), item.getName());
    }
}
