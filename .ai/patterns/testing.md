# Testing

Canonical: [Mockito unit tests](../../src/reference-test/java/com/learningenglish/reference/ReferenceItemServiceTest.java), [real persistence/HTTP integration](../../src/reference-test/java/com/learningenglish/reference/ReferenceItemIT.java), [prod isolation](../../src/reference-test/java/com/learningenglish/reference/ProductionIsolationIT.java). *Test uses Surefire; *IT uses Failsafe on verify. Test observable behavior and error boundaries. [Commands and database limits](../TESTING.md); H2 does not prove PostgreSQL behavior.
