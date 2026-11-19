# Controller

Canonical: [ReferenceItemController](../../src/reference/java/com/learningenglish/reference/ReferenceItemController.java). Constructor inject a service; validate immutable request DTOs. Creation returns 201 and Location, reads return typed DTOs. No persistence/transactions/business rules in HTTP layer. Demo has a profile guard because it is not a production endpoint.
