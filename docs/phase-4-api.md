# Phase 4: Placement Add Offer backend API

## Endpoints and security

All six endpoints require an authenticated, verified account linked to a current Employee whose department matches OUTREACH_DEPARTMENT_ID. ADMIN and USER alone do not grant access. HTTP rules and service method authorization both call the existing OutreachAuthorization policy. Service authorization has a no-argument entry point that safely reads the security context for non-HTTP callers too. Revocation is checked on reads and lookup requests as well as creation. Existing Google OAuth, local authentication, CSRF and course rules are unchanged.

| Endpoint | Success |
| --- | --- |
| GET /api/placements | 200, array of existing placement DTOs ordered by ID |
| POST /api/placements | 201, Location: /api/placements/{id}, persisted DTO |
| GET /api/placements/{id} | 200, persisted DTO |
| GET /api/placement-options/organisations | 200, array of {id,name} |
| GET /api/placement-options/domains | 200, array of {id,label} |
| GET /api/placement-options/specialisations | 200, array of {id,code,name} |

Domain labels join the actual program, batch and qualification fields with ` · `, omitting blank/missing pieces. If all are absent, the label is `Domain #<id>`. Organisation and specialisation names remain nullable if that is what the authoritative master contains. Lookups are sorted deterministically by the relevant master fields and ID. An empty master table returns an empty array, not an error.

Example POST body (IDs must exist):

```json
{
  "organisationId": 1,
  "profile": "Software Engineer",
  "description": "Graduate recruitment opportunity",
  "domainIds": [1, 2],
  "specialisationIds": [3, 4],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

Example response shape (illustrative IDs/labels):

```json
{
  "id": 12,
  "organisation": {"id": 1, "name": "Example Organisation"},
  "profile": "Software Engineer",
  "description": "Graduate recruitment opportunity",
  "domains": [
    {"id": 1, "label": "Computer Science · 2026 · BTech"},
    {"id": 2, "label": "Engineering · 2027 · MTech"}
  ],
  "specialisations": [
    {"id": 3, "code": "AI", "name": "Artificial Intelligence"},
    {"id": 4, "code": "SYS", "name": "Systems"}
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

Selections in responses are sorted by ID. Empty selections remain `[]`; missing grade is returned as null. The response contains DTOs only, without account credentials or JPA relationship graphs. No creator field exists in the Phase 3 schema, so none is added or accepted from the client.

## Exact input rules

* organisationId: required positive signed 64-bit integer, referencing an existing organisation.
* domainIds and specialisationIds: required JSON arrays, including when empty. Null/missing arrays, null/nonpositive members, duplicate IDs and nonexistent references are rejected. Elements must be integer JSON tokens within signed 64-bit storage. No implicit master creation.
* profile: required nonblank JSON string, at most 150 Java string units before stripping surrounding whitespace.
* description: required nonblank JSON string, at most 5,000 Java string units before stripping surrounding whitespace.
* The text maxima are explicit API input limits introduced for this phase's overlength validation; they do not change the Phase 3 TEXT schema or assert an academic business rule. Java/Jakarta Size counts UTF-16 code units. Whitespace is stripped for persistence after validation.
* maximumIntake: required integer JSON token from 1 through 2,147,483,647. Fractional tokens (including 1.0), strings, booleans and overflow are rejected rather than coerced/truncated.
* minimumGrade: optional/null; otherwise an ordinary JSON integer or decimal number with at most 13 integer digits and 6 fractional digits. Scientific notation, numeric strings, booleans, arrays, NaN and Infinity are unsupported. Values use BigDecimal throughout, avoiding binary floating-point rounding. There is no assumed GPA/percentage bound; negative values within storage precision remain accepted pending a defined grade scale.
* Strict parsing is scoped to PlacementCreateRequest only. Unknown fields, duplicate JSON properties, wrong types and malformed JSON are rejected. Caller-supplied createdBy, employeeId, role or departmentId is never trusted or persisted.

Zero selections mean no restriction in that dimension. NULL grade means no minimum-grade restriction. Each selected domain or specialisation creates exactly one filter row; no Cartesian product. Multiple choices are independent. No schema change was required.

## Layers and transactions

Controller maps HTTP, uses @Valid, delegates to the service and sets 201/Location. PlacementService independently validates the DTO for direct callers, rejects duplicate IDs, resolves existing references in batches, constructs the aggregate and saveAndFlush()es it within one @Transactional method. Flush surfaces constraints before success. DTO mapping occurs inside the transaction while lazy relationships are available. A failure rolls back the offer and every filter. Read/lookup services use read-only transactions. Repositories retain their Phase 3 JPA interfaces; they contain no business rules and are not exposed as REST repositories.

The application is configured with open-in-view=false. No frontend or API code needs to traverse detached entities. There are no edit/delete/approval endpoints in this phase.

## Central error contract

```json
{
  "code": "INVALID_REFERENCE",
  "message": "One or more referenced records do not exist.",
  "fieldErrors": {"domainIds": "Contains an ID that does not exist."}
}
```

| Status | Code / situation |
| --- | --- |
| 400 | MALFORMED_REQUEST: invalid JSON shape/types/numeric representation |
| 400 | VALIDATION_ERROR: missing/invalid values, excess size/precision, duplicate IDs, invalid path ID |
| 400 | INVALID_REFERENCE: an organisation/domain/specialisation reference is absent |
| 401 | UNAUTHENTICATED or existing SESSION_REVOKED behavior |
| 403 | FORBIDDEN: current Outreach policy denies access |
| 403 | CSRF_INVALID: missing/invalid CSRF token |
| 404 | PLACEMENT_NOT_FOUND: valid ID does not identify a placement |
| 409 | DATA_CONFLICT: Spring/Hibernate database integrity failure, including a reference race |
| 500 | INTERNAL_ERROR: unexpected server fault; generic message without stack traces/internal details |

fieldErrors is optional and omitted when empty. Existing course error codes/messages and authentication fields remain intact. Framework HTTP errors retain their status instead of becoming generic 500s. Anonymous mutations without a valid CSRF token may fail with 403 before the authentication check; with a valid token the protected endpoint returns 401. The existing /api/csrf token/header flow is unchanged.

## Verification and demo

PlacementApiTests use isolated H2 data and real session login, controllers, method-security proxies and services. They intentionally have no enclosing test transaction: creation commits, and real constraint failure after partial writes proves transaction rollback. Synthetic persistence failure also checks sanitized 500 output and rollback. Existing Phase 2 tests now use the real placement endpoint instead of a test-only controller, retaining their authorization expectations and expecting 201 for successful creation.

For a manual API demo, provision a trusted employee and configure Outreach as documented in Phase 2, then sign in. Fetch /api/csrf and send its header with POST using IDs obtained from the protected option endpoints. Follow the returned Location to confirm the offer. Repeat with empty arrays/null grade, a duplicate selection, a missing reference, missing CSRF, and a revoked employee association. Expected statuses are listed above. Do not use production master records as test fixtures.

No real Google credentials or live database are required by automated tests. Live Google consent/callback behavior was not changed or reconfigured. Academic grade scale remains the only domain-rule question; current API precision and format are explicit above.

Final audit (8 December 2026, application `6bae742`): 179 backend tests passed (87 other regressions plus 92 placement API/integration cases), with zero failures/errors/skips. All 92 frontend tests, backend JAR build, frontend production build and Oxlint passed. Tests include all nine selection combinations, numeric/text boundaries, strict JSON formats, missing/duplicate references, protected reads/lookups, direct-service authorization, CSRF, deterministic DTOs, and rollback after writes. Generated outputs and credentials were excluded from commits.
