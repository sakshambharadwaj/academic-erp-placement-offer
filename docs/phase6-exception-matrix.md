# Executed exception and integration matrix

Run: 6 December 2026, Java 21 / Node 24, application commit `c308a8b`.
These are **automated live HTTP + SQL results** against actual Spring Boot and Vite,
not mocked controller tests. All data and identities in this historical run are synthetic. Real Google
login was not verified by this run. A subsequent user-confirmed Outreach check is
recorded in `evidence/final-manual-oauth.json`; separate Admin and Normal User
Google-login demonstrations remain unverified. See `evidence/phase6-live.json` for machine-readable results,
`evidence/phase6-browser.json` for actual Chrome form checks, and
`evidence/phase6-fresh-clone.json` for the independently cloned application run.

## Reproduce

Follow `phase6-readiness.md` to build and run `scripts/verify_live.py`. It creates a
new temporary H2 database, provisions approved synthetic identity bindings, logs
in three distinct local accounts, and runs the following exact requests through
`http://localhost:5173`. It does not accept an existing database URL.

For mutations marked valid CSRF, first GET `/api/csrf` using the same cookie jar,
then supply the returned headerName/token pair. Local login is form-urlencoded
POST `/api/auth/login` with email and the generated private temporary password.
The ordinary User is registered through the public registration API. Outreach and
Admin bindings are synthetic fixtures; they do not prove Google's verification.
Do not copy session cookies, CSRF tokens or runtime credential files into Git.

| Scenario | Preconditions | Request | Expected | Observed | Code |
| --- | --- | --- | --- | --- | --- |
| 1. Vite proxy reaches backend | Anonymous; CSRF absent/not needed | `GET /api/hello` | 200 | 200 PASS | — |
| 2. Outreach local session | Signed-in demo Outreach; CSRF absent/not needed | `GET /api/auth/me` | 200 | 200 PASS | — |
| 3. Admin local session | Signed-in demo Admin without Outreach; CSRF absent/not needed | `GET /api/auth/me` | 200 | 200 PASS | — |
| 4. Normal User local session | Signed-in ordinary demo User; CSRF absent/not needed | `GET /api/auth/me` | 200 | 200 PASS | — |
| 5. organisations options | Signed-in demo Outreach; CSRF absent/not needed | `GET /api/placement-options/organisations` | 200 | 200 PASS | — |
| 6. domains options | Signed-in demo Outreach; CSRF absent/not needed | `GET /api/placement-options/domains` | 200 | 200 PASS | — |
| 7. specialisations options | Signed-in demo Outreach; CSRF absent/not needed | `GET /api/placement-options/specialisations` | 200 | 200 PASS | — |
| 8. Multiple selections create | Signed-in demo Outreach; CSRF valid | `POST /api/placements` | 201 | 201 PASS | — |
| 9. GET saved offer | Signed-in demo Outreach; CSRF absent/not needed | `GET /api/placements/1` | 200 | 200 PASS | — |
| 10. No restrictions create | Signed-in demo Outreach; CSRF valid | `POST /api/placements` | 201 | 201 PASS | — |
| 11. Missing organisation | Signed-in demo Outreach; CSRF valid | `POST /api/placements` | 400 | 400 PASS | VALIDATION_ERROR |
| 12. Invalid organisation | Signed-in demo Outreach; CSRF valid | `POST /api/placements` | 400 | 400 PASS | VALIDATION_ERROR |
| 13. Unknown organisation | Signed-in demo Outreach; CSRF valid | `POST /api/placements` | 400 | 400 PASS | INVALID_REFERENCE |
| 14. Empty profile | Signed-in demo Outreach; CSRF valid | `POST /api/placements` | 400 | 400 PASS | VALIDATION_ERROR |
| 15. Empty description | Signed-in demo Outreach; CSRF valid | `POST /api/placements` | 400 | 400 PASS | VALIDATION_ERROR |
| 16. Zero intake | Signed-in demo Outreach; CSRF valid | `POST /api/placements` | 400 | 400 PASS | VALIDATION_ERROR |
| 17. Negative intake | Signed-in demo Outreach; CSRF valid | `POST /api/placements` | 400 | 400 PASS | VALIDATION_ERROR |
| 18. Invalid grade format | Signed-in demo Outreach; CSRF valid | `POST /api/placements` | 400 | 400 PASS | MALFORMED_REQUEST |
| 19. Unknown domain | Signed-in demo Outreach; CSRF valid | `POST /api/placements` | 400 | 400 PASS | INVALID_REFERENCE |
| 20. Unknown specialisation | Signed-in demo Outreach; CSRF valid | `POST /api/placements` | 400 | 400 PASS | INVALID_REFERENCE |
| 21. Duplicate domains | Signed-in demo Outreach; CSRF valid | `POST /api/placements` | 400 | 400 PASS | VALIDATION_ERROR |
| 22. Duplicate specialisations | Signed-in demo Outreach; CSRF valid | `POST /api/placements` | 400 | 400 PASS | VALIDATION_ERROR |
| 23. Unauthenticated create | Anonymous; CSRF valid | `POST /api/placements` | 401 | 401 PASS | UNAUTHENTICATED |
| 24. Ordinary User denied | Signed-in ordinary demo User; CSRF valid | `POST /api/placements` | 403 | 403 PASS | FORBIDDEN |
| 25. Non-Outreach Admin denied | Signed-in demo Admin without Outreach; CSRF valid | `POST /api/placements` | 403 | 403 PASS | FORBIDDEN |
| 26. Missing CSRF | Signed-in demo Outreach; CSRF absent/not needed | `POST /api/placements` | 403 | 403 PASS | CSRF_INVALID |
| 27. Invalid CSRF | Signed-in demo Outreach; CSRF invalid | `POST /api/placements` | 403 | 403 PASS | CSRF_INVALID |
| 28. Database conflict and rollback | Signed-in demo Outreach; CSRF valid | `POST /api/placements` | 409 | 409 PASS | DATA_CONFLICT |
| 29. Revoked Outreach denied | Signed-in demo Outreach; CSRF valid | `POST /api/placements` | 403 | 403 PASS | FORBIDDEN |
| 30. Existing course catalog | Signed-in ordinary demo User; CSRF absent/not needed | `GET /api/courses` | 200 | 200 PASS | — |
| 31. User cannot update course | Signed-in ordinary demo User; CSRF valid | `PUT /api/courses/17` | 403 | 403 PASS | FORBIDDEN |
| 32. Admin updates course | Signed-in demo Admin without Outreach; CSRF valid | `PUT /api/courses/17` | 200 | 200 PASS | — |
| 33. Admin deletes course | Signed-in demo Admin without Outreach; CSRF valid | `DELETE /api/courses/17` | 204 | 204 PASS | — |
| 34. Persistence after backend restart | Signed-in demo Outreach; CSRF absent/not needed | `GET /api/placements/1` | 200 | 200 PASS | — |

## Exact request bodies and explanations

GET/DELETE requests have no JSON body. Every JSON body below was sent with Content-Type application/json.

### 1. Vite proxy reaches backend

Real browser-origin proxy reaches running Spring Boot.

### 2. Outreach local session

Session cookie authenticates the API; this is not a Google login.

### 3. Admin local session

Session cookie authenticates the API; this is not a Google login.

### 4. Normal User local session

Session cookie authenticates the API; this is not a Google login.

### 5. organisations options

Existing master records, not newly created by the offer.

### 6. domains options

Existing master records, not newly created by the offer.

### 7. specialisations options

Existing master records, not newly created by the offer.

### 8. Multiple selections create

Two domains and two specialisations create four independent filter rows.

```json
{
  "organisationId": 9001,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 9. GET saved offer

Response matches persisted offer.

### 10. No restrictions create

Zero filter rows and NULL grade mean unrestricted.

```json
{
  "organisationId": 9001,
  "profile": "Live unrestricted",
  "description": "Synthetic live offer",
  "domainIds": [],
  "specialisationIds": [],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 11. Missing organisation

Required reference.

```json
{
  "organisationId": null,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 12. Invalid organisation

Positive ID required.

```json
{
  "organisationId": -1,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 13. Unknown organisation

Existing organisation required.

```json
{
  "organisationId": 999999,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 14. Empty profile

Nonblank profile required.

```json
{
  "organisationId": 9001,
  "profile": "",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 15. Empty description

Nonblank description required.

```json
{
  "organisationId": 9001,
  "profile": "Live integration engineer",
  "description": " ",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 16. Zero intake

Positive maximum intake required.

```json
{
  "organisationId": 9001,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": 0
}
```

### 17. Negative intake

Positive maximum intake required.

```json
{
  "organisationId": 9001,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": -1
}
```

### 18. Invalid grade format

Grade must be a plain JSON decimal, not a string/exponent.

```json
{
  "organisationId": 9001,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": "1e2",
  "maximumIntake": 10
}
```

### 19. Unknown domain

Every domain reference must exist.

```json
{
  "organisationId": 9001,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    999999
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 20. Unknown specialisation

Every specialisation reference must exist.

```json
{
  "organisationId": 9001,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    999999
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 21. Duplicate domains

One row per unique selection.

```json
{
  "organisationId": 9001,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9001
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 22. Duplicate specialisations

One row per unique selection.

```json
{
  "organisationId": 9001,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9001
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 23. Unauthenticated create

Valid CSRF does not authenticate a caller.

```json
{
  "organisationId": 9001,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 24. Ordinary User denied

USER is not Outreach membership.

```json
{
  "organisationId": 9001,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 25. Non-Outreach Admin denied

ADMIN is not Outreach membership.

```json
{
  "organisationId": 9001,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 26. Missing CSRF

Session cookies alone do not authorize mutations.

```json
{
  "organisationId": 9001,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 27. Invalid CSRF

CSRF_INVALID is distinct from FORBIDDEN.

```json
{
  "organisationId": 9001,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 28. Database conflict and rollback

A temporary demo-only DB constraint fails after writes; the transaction rolls back the offer and filters.

```json
{
  "organisationId": 9001,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 29. Revoked Outreach denied

Current membership is checked without logging out.

```json
{
  "organisationId": 9001,
  "profile": "Live integration engineer",
  "description": "Synthetic live offer",
  "domainIds": [
    9001,
    9002
  ],
  "specialisationIds": [
    9001,
    9002
  ],
  "minimumGrade": null,
  "maximumIntake": 10
}
```

### 30. Existing course catalog

Ordinary users retain course read access.

### 31. User cannot update course

Course writes stay Admin-only.

```json
{
  "courseCode": "AI101",
  "name": "Live updated course",
  "credits": 3,
  "capacity": 30,
  "schedule": "Demo Monday",
  "specialization": "Demo systems",
  "prerequisiteIds": []
}
```

### 32. Admin updates course

Existing course update still works.

```json
{
  "courseCode": "AI101",
  "name": "Live updated course",
  "credits": 3,
  "capacity": 30,
  "schedule": "Demo Monday",
  "specialization": "Demo systems",
  "prerequisiteIds": []
}
```

### 33. Admin deletes course

Only disposable synthetic course data is changed.

### 34. Persistence after backend restart

Saved rows survive restart; initialization inserts are not rerun.

## SQL inspection and reversible fault injection

Only the runner executes these mutations, on its newly allocated disposable DB.
`9001`/`9002` are synthetic fixture IDs. Replace `<id>` in read-only queries with
the returned placement ID (1 in this run). SQL shell invocation and generated DB
password stay in the private temporary directory. Never use the fault on real data.

```sql
SELECT id, organisation, intake, minimum_grade FROM placement WHERE id = 1;
SELECT placement_id, domain, specialisation
FROM placement_filter WHERE placement_id = 1 ORDER BY id;
SELECT COUNT(*) FROM placement;
SELECT COUNT(*) FROM placement_filter;
-- Permit existing rows, but fail a new write selecting specialisation 9002:
ALTER TABLE placement_filter ADD CONSTRAINT demo_fault
 CHECK (specialisation IS NULL OR specialisation <> 9002) NOCHECK;
-- POST the multiple-selection body above: observed 409 DATA_CONFLICT.
ALTER TABLE placement_filter DROP CONSTRAINT demo_fault;
-- Count rows again: no additional parent or child rows.
-- Revocation, same authenticated cookie jar:
UPDATE accounts SET employee_id = NULL WHERE id = 9001;
-- POST again: observed 403 FORBIDDEN.
UPDATE accounts SET employee_id = 9001 WHERE id = 9001;
```

The temporary constraint is dropped in `finally`. The runner always terminates its
own servers and never stops another process. The database is retained privately
under the temporary directory for inspection; it is never copied into Git.

Observed restricted rows:

```text
ID | ORGANISATION | INTAKE | MINIMUM_GRADE
1  | 9001         | 10     | null
(1 row, 2 ms)
PLACEMENT_ID | DOMAIN | SPECIALISATION
1            | 9001   | null
1            | 9002   | null
1            | null   | 9001
1            | null   | 9002
(4 rows, 0 ms)
```

Observed unrestricted filter count:

```text
FILTER_COUNT
0
(1 row, 3 ms)
```

Rollback counts (placements, filters): `['2', '4']` before and `['2', '4']` after. Sequence IDs may be consumed by rolled-back inserts.

## Browser and limits of evidence

Headless Chrome executed the actual React login, validation, two offer submissions,
confirmation, logout and ordinary-User/non-Outreach-Admin navigation flows. No
browser API interception or mocked responses were used. The success screenshot
contains synthetic data only. Course update/delete and revocation were verified
through the live API; they were not manually clicked through in this browser run.

The OAuth initiation returned 302 to accounts.google.com with the correct Vite
callback. Dummy client configuration was used, and no request was followed to Google.
On 8 December 2026, the user verified the Outreach Google-login flow in Safari: `/api/auth/me` returned `canCreatePlacement: true`, offer submission returned HTTP 201, and a separate `GET /api/placements/2` retrieved the saved offer. This is user-confirmed manual evidence, not an automated browser observation. Separate Admin and Normal User Google-login demonstrations are **not yet verified**. Complete the remaining checklist in `viva-guide.md` before claiming full viva readiness.
