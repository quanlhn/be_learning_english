package com.learningenglish.reference;

import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.JpaRepository;

@Profile("reference & !prod")
public interface ReferenceItemRepository extends JpaRepository<ReferenceItem, Long> {
}
