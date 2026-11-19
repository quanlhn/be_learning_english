# Exception handling

Canonical: [ApiExceptionHandler](../../src/main/java/com/learningenglish/shared/error/ApiExceptionHandler.java), [ResourceNotFoundException](../../src/main/java/com/learningenglish/shared/error/ResourceNotFoundException.java). ProblemDetail with safe text and field/message violations. Explicit advice priority is required before Boot's ProblemDetails advice. Never include raw rejected values, request bodies or SQL. Add domain exceptions only as needed; integration tests assert public contract.
