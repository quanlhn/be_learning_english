package com.learningenglish.reference;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReferenceItemRequest(@NotBlank @Size(max = 120) String name) {
}
