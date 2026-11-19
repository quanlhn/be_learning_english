# Transactions

Canonical: [ReferenceItemService](../../src/reference/java/com/learningenglish/reference/ReferenceItemService.java). Class-level read-only transaction, method-level write override. Proxy-invoked service owns the unit of work; avoid self-invocation assumptions. Open-in-view disabled; map before returning. No external I/O or asynchronous behavior is demonstrated. Add locking/isolation only for an actual consistency requirement.
