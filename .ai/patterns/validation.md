# Validation

Canonical: [request constraints](../../src/reference/java/com/learningenglish/reference/ReferenceItemRequest.java), [HTTP validation](../../src/reference/java/com/learningenglish/reference/ReferenceItemController.java), [negative tests](../../src/reference-test/java/com/learningenglish/reference/ReferenceItemIT.java). Jakarta @NotBlank/@Size plus @Valid at request boundary. Constraints apply before mapper trimming; invalid JSON/type errors produce 400. Recheck domain invariants for non-HTTP callers when such callers are added.
