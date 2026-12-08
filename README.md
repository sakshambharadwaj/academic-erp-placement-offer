# Academic ERP: Courses and Placement Offers

This project contains a React frontend and a Spring Boot backend. The backend
implements **Course Update/Delete (use case 2.3)** and **Placement Add Offer (use case 8.4)** from
`Academic ERP Project Usecases.pdf`.

The backend follows the layered package structure used by the Vehicle Service
Management starter:

```text
backend/src/main/java/com/example/backend/
  controller/   HTTP endpoints
  dto/          API request and response models
  entity/       JPA entities and role enum
  exception/    Domain exceptions and API exception handling
  repository/   Spring Data repositories
  service/      Business logic and demo-data seeding
  security/     Spring Security and UserDetails configuration
```

## Requirements

- Node.js 24.15+ recommended (tested with 24.22.1); Node 22.22.2+ is also supported.
  The frontend test tooling requires these versions; use npm and the lockfile.
- Java 21

## Start the frontend

In a PowerShell terminal:

```powershell
cd frontend
npm ci
npm run dev
```

Open `http://localhost:5173` and keep this server running. Vite is pinned to
port 5173 so the OAuth callback matches the Google client configuration. Vite
forwards API and OAuth requests to the backend.

## Backend: Course Update/Delete

In your Google OAuth web client, allow this redirect URI:
`http://localhost:5173/login/oauth2/code/google`. Then, in a second PowerShell
terminal, start the backend:

```powershell
cd backend
.\run-local.ps1
```

The launcher loads OAuth settings and the admin allowlist from `backend/.env`.
This local file is git-ignored. No private `.env` is distributed with this repository. Do not commit credentials
or share their contents. For a fresh checkout, copy `.env.example` to `.env`, fill in the Google client ID and secret,
and set `ADMIN_EMAILS` to the verified Google account emails that should be
administrators:

```powershell
Copy-Item .env.example .env
```

The default redirect URI is
`http://localhost:5173/login/oauth2/code/google`. If the OAuth callback differs,
update `GOOGLE_REDIRECT_URI` in `.env`. If port 5173 is occupied, stop the other
dev server before starting this frontend.

### Admin accounts and passwords

Admin emails are read from `ADMIN_EMAILS` in the ignored `.env` file. They can
also be overridden for a launch with `-AdminEmails`.

Each admin must first sign in with the matching verified Google account. The
frontend then offers **Set password** to enable email/password sign-in as well.
There are no shared or default admin passwords. Passwords are private credentials:
they are stored only as BCrypt hashes in the local database and must not be added
to this README or committed to source control.

To add another admin, include their email in `-AdminEmails` when launching
`run-local.ps1`, for example:

```powershell
.\run-local.ps1 -AdminEmails 'admin1@example.edu,admin2@example.edu'
```

The added address must also complete Google sign-in with a verified email before
it receives the Admin role.

The backend stores data in a local H2 file database under `backend/data`. Google
accounts not in `ADMIN_EMAILS` receive the `USER` role. Normal Users can view and
filter the course catalog, but only Admins can update or delete courses. The
frontend supports email/password registration and login as well as **Continue
with Google**. New local registrations always start as Normal Users; an allowlisted
email is only granted `ADMIN` after Google confirms the email is verified. Once
signed in with Google, an account can set a local password and use either sign-in
method. Passwords are stored as BCrypt hashes.
Course creation is out of scope (use case 2.2). To make use case 2.3 testable, the
backend seeds 25 demo courses and prerequisite links when the catalog contains
fewer than 25 courses, without overwriting existing courses.

Authentication endpoints:

- `POST /api/auth/register` — create a Normal User account with `email` and
  `password` (minimum 8 characters; maximum 72 UTF-8 bytes)
- `POST /api/auth/login` — email/password session login
- `GET /api/auth/me` — get the signed-in email, role, and local-password status
- `POST /api/auth/password` — set a local password while signed in with Google
- `POST /logout` — end the current session

The registration, login, password setup, and logout requests require the CSRF
token from `GET /api/csrf`. The frontend handles this automatically.

Course API:

- `GET /api/courses` — list courses (Admin and Normal User)
- `GET /api/courses/{id}` — get a course (Admin and Normal User)
- `PUT /api/courses/{id}` — update course details and prerequisite IDs (Admin only)
- `DELETE /api/courses/{id}` — delete a course (Admin only); dependent courses remain and
  their link to the deleted prerequisite is removed

The update body requires `courseCode`, `name`, `credits`, `capacity`, `schedule`,
`specialization`, and `prerequisiteIds` (an array of existing course IDs).
Updates and deletes require a CSRF token. Fetch `GET /api/csrf` with the logged-in
session to receive the token and header name, then include that header in each
mutation request. Invalid input returns 400, missing courses 404, and conflicting
course codes or invalid prerequisite references 409.

## Checks

```powershell
# From frontend
npm test
npm run build
npm run lint

# From backend
.\mvnw.cmd test
```

## Phase 2 security and Outreach access

See [the security design and demo guide](docs/phase-2-security.md) for the ER mapping,
verified Google identity linking, current employee membership checks, revocation,
and legacy account reconciliation. ADMIN/USER roles do not grant Outreach access.
Set `OUTREACH_DEPARTMENT_ID` to a trusted department ID; the default denies access.
The ignored `.env` can supply this value to the PowerShell launcher.

`GET /api/auth/me` adds `canCreatePlacement` while preserving its existing fields.
Phase 2 established the authorization boundary. Phase 4 now implements the
backend offer endpoints; Phase 5 adds the capability-gated React form.

Automatic email-only account merging is disabled. A pre-existing local account
or legacy unbound Google account requires trusted reconciliation before linking;
new Google identities are bound by issuer and subject. Existing local USER login
continues to work. Legacy ADMIN accounts also require verified identity binding.

The [manual H2 schema extension](backend/sql/phase2-h2.sql) documents the added
Employee/Department tables and security integration fields. Back up existing data
before deployment. Tests use synthetic identities and an isolated in-memory DB.

## Phase 3 placement persistence

The five ER entities and independent eligibility-filter persistence were introduced
in Phase 3. See the
[database design, conceptual diagram, ORM and upgrade guide](docs/phase-3-persistence.md).
Production schema scripts are under `backend/sql/phase3`; synthetic INSERT fixtures
are isolated under `backend/src/test/resources/sql` and must not be run on live data.
Empty selections mean unrestricted per dimension; a null minimum grade means no
minimum. `intake` stores the positive maximum intake. Grade scale is still unspecified.

## Phase 4 placement backend API

Verified Outreach employees can create offers with `POST /api/placements` and read
`GET /api/placements/{id}`. `GET /api/placements` lists all offers in ascending ID order using the same Outreach authorization. Protected master options are available under
`/api/placement-options/{organisations,domains,specialisations}`. See the
[request/response contract, validation rules and error/demo guide](docs/phase-4-api.md).
Creation requires the existing CSRF token and persists the complete offer atomically.
The React placement form is implemented in Phase 5 below.

## Phase 5 placement frontend

After signing in, accounts with `canCreatePlacement: true` see **Create placement
offer** beside **Courses**. The form uses protected master lookups, independent
checkbox groups, exact decimal JSON serialization, and the existing session/CSRF
flow. Success displays the saved server response. It does not add edit/delete or
approval features. Course and authentication screens are preserved.

See the [frontend behavior, test coverage and manual checks](docs/phase-5-frontend.md).
Run `npm ci`, `npm test`, `npm run build`, and `npm run lint` from `frontend`.

## View All Placement Offers

Accounts with `canCreatePlacement: true` see **View Offers** beside **Create placement
offer**. The read-only table displays Placement ID, Organisation, Job Profile,
Domains, Specialisations, Minimum Grade and Maximum Intake. Empty domain or
specialisation selections and a null minimum grade display **Unrestricted**.
The view reuses the existing DTO and does not add editing, deletion or schema changes.

## Phase 6: submission and viva

See [readiness, fresh-clone setup and reproducible live checks](docs/phase6-readiness.md),
[the viva guide](docs/viva-guide.md), [executed exception matrix](docs/phase6-exception-matrix.md),
and [the database design PDF](output/pdf/academic-erp-placement-database-design.pdf).
Final audit (8 December 2026, application `6bae742`): **179 backend tests**
and **92 frontend tests** passed; backend JAR build, frontend production build and
Oxlint passed. No backend linter is configured. See `docs/evidence/phase6-regression.json`.

On 8 December 2026, the user verified the Outreach Google-login flow in Safari: `/api/auth/me` returned `canCreatePlacement: true`, offer submission returned HTTP 201, and a separate `GET /api/placements/2` retrieved the saved offer. This is user-confirmed manual evidence, not an automated browser observation. Separate Admin and Normal User Google-login demonstrations are **not yet verified**.
