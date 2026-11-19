# Entity

Canonical: [ReferenceItem](../../src/reference/java/com/learningenglish/reference/ReferenceItem.java), [migration](../../src/reference/resources/db/reference/V1__create_reference_item.sql). Protected JPA constructor, explicit table/column constraints, identity key. Schema belongs to reviewed Flyway SQL; Hibernate validates it. Do not introduce a generic base entity/audit framework before requirements exist.
