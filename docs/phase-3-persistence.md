# Phase 3: Placement Add Offer persistence

## Design recorded before implementation

Source: supplied Academic-ERP ErDiagram.jpeg. Confirmed attributes:

| ER entity | Attributes shown |
| --- | --- |
| Placement | id (PK), organisation (FK), profile, description, intake, minimum_grade |
| Placement_Filter | id (PK), placement_id (FK), specialisation (FK), domain (FK) |
| Organisations | id (PK), name, address |
| Domains | domain_id (PK), program, batch, capacity, qualification |
| Specialisation | specialisation_id (PK), code (unique, not null), name, description, year, credits_required |

The arrows establish Placement.organisation → Organisations.id and Placement_Filter.placement_id/domain/specialisation → the corresponding primary keys. The diagram does not specify crow's-foot cardinalities, filter nullability, SQL types/lengths, or whether a filter row is a pair. There is no Domain-to-Specialisation FK. Course.specialization remains unrelated legacy free text.

The following minimal implementation decisions resolve those gaps using the stated independent-selection requirements:

* One organisation can have zero or more placements; each placement requires exactly one existing organisation.
* One placement owns zero or more filter rows. Each filter row belongs to exactly one placement and selects exactly one domain OR one specialisation. A CHECK rejects both-null and both-populated rows.
* Each master reference can appear in filters for multiple placements. UNIQUE(placement_id, domain) and UNIQUE(placement_id, specialisation) prohibit repeated choices within an offer. H2 permits multiple nulls in these unique constraints; this is covered by tests.
* A selection of D domains and S specialisations produces D+S filter rows, never a Cartesian product. Example: domains 1,2 and specialisations 3,4,5 create (1,NULL), (2,NULL), (NULL,3), (NULL,4), (NULL,5).
* Zero domain rows means no domain restriction; zero specialisation rows means no specialisation restriction. Zero total rows means both dimensions unrestricted. No sentinel/all row and no snapshot of all current masters is stored. Future master additions remain covered by unrestricted dimensions.
* OR applies within a dimension; independent restrictions combine with AND. A future eligibility query must use `NOT EXISTS(domain filter) OR matching domain filter`, and the equivalent specialisation condition. An inner join alone would incorrectly exclude unrestricted offers. No eligibility-query API is implemented in this phase.
* NULL minimum_grade means no grade restriction, not zero. Grade uses BigDecimal / DECIMAL(19,6), allowing 13 integer and 6 fractional digits. This is a documented technical storage bound, not a GPA/percentage scale: no minimum/maximum grade CHECK is imposed. JPA validation rejects excess precision rather than silently rounding. Changing precision requires coordinated entity/SQL changes after scale confirmation.
* intake is the ER field for required maximum intake: Integer / INTEGER NOT NULL CHECK(intake>0). The technical maximum is 2,147,483,647. No organisation/profile uniqueness, domain-specialisation compatibility restriction, or intake upper business limit is invented.
* profile and description are required nonblank inputs. Profile uses TEXT and description uses TEXT; no arbitrary job-text length limit. Master strings use VARCHAR(255), with master descriptions/addresses TEXT. Nullable master attributes remain nullable unless the ER explicitly marks them required.
* The ER Specialisation.year attribute maps to academic_year to avoid the H2 reserved word YEAR. Domain batch is a string so cohort labels are not forced into an assumed year format. Other counts use Integer. These are implementation types, not new business validation rules.
* No created-by/audit fields are added because they are absent from these ER entities and not requested for this phase. Existing security integration is unchanged.

## Conceptual class diagram and ORM

```mermaid
classDiagram
  Organisation "1" <-- "0..*" Placement : organisation
  Placement "1" *-- "0..*" PlacementFilter : owns
  PlacementFilter "0..*" --> "0..1" Domain : domain
  PlacementFilter "0..*" --> "0..1" Specialisation : specialisation
  note for PlacementFilter "Exactly one of domain or specialisation; never both"
  Placement : Long id
  Placement : String profile
  Placement : String description
  Placement : Integer intake
  Placement : BigDecimal minimumGrade (nullable)
```

| Java entity | SQL table / PK | Relationship mapping |
| --- | --- | --- |
| Organisation | organisations / id | Authoritative master; no cascade from Placement |
| Domain | domains / domain_id | Authoritative master; no cascade from filter |
| Specialisation | specialisation / specialisation_id | Authoritative master; unique non-null code |
| Placement | placement / id | Lazy mandatory ManyToOne organisation; OneToMany owned filters with cascade ALL and orphanRemoval |
| PlacementFilter | placement_filter / id | Lazy mandatory ManyToOne placement; nullable ManyToOne domain/specialisation with XOR CHECK |

All new IDs use BIGINT identity generation. Master references are resolved from existing records; persisting a placement never creates an organisation/domain/specialisation implicitly. Removing a placement removes only its owned filters; deleting a referenced master is restricted by FK constraints. Removing a filter does not delete a master. The owning filter placement_id column holds the relationship. Collections are exposed read-only and selected-dimension getters return independent lists.

Named indexes cover placement.organisation and filter placement/domain/specialisation access. Database constraints remain authoritative when JPA validation is bypassed. No repository is exposed as a REST endpoint. No controller/service API, offer form, OAuth change or placement seeder is included.

## SQL deliverables and non-destructive upgrade

* `backend/sql/phase3/create_placement.sql`: creates only the five new tables, PKs, required columns, FKs and Specialisation code uniqueness. Strict CREATE deliberately fails on existing tables instead of treating an unknown schema as compatible.
* `backend/sql/phase3/alter_placement.sql`: adds named XOR/intake/selection constraints and indexes. It is repeatable for this known schema and never deletes or updates rows. Existing invalid rows cause an error; no silent data repair is performed. IF NOT EXISTS only recognizes names, so verify definitions on an independently managed schema.
* `backend/src/test/resources/sql/insert_placement_fixture.sql`: insert deliverable for an EMPTY DISPOSABLE database only. It contains synthetic master records and two example offers. It is neither packaged with production resources nor automatically run. It must not be applied to authoritative master data.

Upgrade procedure:

1. Stop the application and back up the H2 files. Record the current schema/row counts and existing security associations. The old `phase2-h2.sql` remains unchanged; do not rerun it for a database already at Phase 2.
2. Inspect the actual database. If any of the five new tables already exist (for example from another ERP module or Hibernate), compare columns, PK/FK definitions, lengths and constraints against the documented mapping. Reuse authoritative records and IDs. Do not run the strict create script blindly, rename/drop tables, or replace records with fixtures. Prepare an explicit additive reconciliation for that database if its structure differs.
3. On a confirmed Phase 2 database without these five tables, run `create_placement.sql`, then `alter_placement.sql` with the H2 RunScript tool using the deployed H2 version. Record applied script hashes and results in the operator's deployment log. H2 DDL may auto-commit: if a step fails, stop and inspect/restore the backup; do not assume a transaction rolled back all DDL or rerun the create script indiscriminately.
4. On a schema that was already correctly created, skip CREATE and verify/apply the ALTER constraints. Constraint failures need explicit review, never automatic deletion/normalization. No production INSERT script is required; organisations/domains/specialisations belong to the authoritative master-data process.
5. Start with `SPRING_JPA_HIBERNATE_DDL_AUTO=validate` to verify the mappings without implicit alteration. Existing local `ddl-auto=update` defaults are preserved for backward-compatible development, but are not the deployment migration mechanism. Hibernate validation does not verify every CHECK/index: inspect the named database constraints too.
6. Confirm old account/employee/department/course/prerequisite records and associations remain intact. Verify OAuth/local-login regressions separately with the deployment configuration. No existing file database was opened or modified during this phase.

The integration test builds a representative old schema, applies the unchanged Phase 2 extension, adds legacy records, and executes both Phase 3 scripts. It asserts preservation of account credentials/role/Google binding/version, employee association/department, courses and prerequisites; validates all five new JPA mappings against the SQL-created tables; checks empty production master tables; re-runs ALTER; rejects a repeated CREATE; and exercises isolated test inserts and SQL constraint failures. A separate test proves invalid pre-existing intake causes ALTER failure without deleting the row.

## Persistence tests and scope

The JPA suite round-trips each of the nine domain/specialisation cardinality combinations twice (grade absent and grade present). It verifies exact selected IDs and D+S rows, nullable grade, six decimal places, technical precision rejection, no invented grade bounds, positive/non-null intake, shared selections across different offers, duplicate restrictions, XOR, all FKs, master-delete restriction, owned-filter removal, no implicit organisation creation, and unrestricted selections after adding new masters.

These persistence tests do not expose an eligibility evaluator or creation API. Future creation code must resolve master IDs, validate client input and call the existing current-record Outreach authorization before saving. Domain-specialisation compatibility rules and the academic grade scale remain unspecified; neither is invented here. Case sensitivity of Specialisation.code follows the database's ordinary unique constraint; no case-insensitive rule is assumed.
