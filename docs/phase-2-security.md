# Phase 2: authentication and Outreach authorization

## Confirmed ER relationships and approved integration

The supplied ER shows Departments(department_id, name, capacity) and Employees(employee_id, first_name, last_name, email UNIQUE NOT NULL, title, photograph_path, department). Employees.department references Departments.department_id. Multiple employees can belong to one department. No employee-management API is added.

The ER does not link authentication Accounts to Employees. The approved security extension adds accounts.employee_id (unique nullable FK), google_issuer/google_subject (unique pair), and security_version. Account has an optional one-to-one employee association; Employee has a many-to-one department relationship. JPA uses lazy references and authorization evaluates them within a read-only transaction. There is no cascade deletion of employee or department records.

```mermaid
classDiagram
    Account "0..1" --> "0..1" Employee : verified association
    Employee "*" --> "0..1" Department : department FK
    Account : googleIssuer
    Account : googleSubject
    Account : securityVersion
    Account : ADMIN or USER
    OutreachAuthorization --> Account : reads current membership
```

Department nullability is not stated by the ER; nullable department is accepted but always denies placement access. No grade/filter assumptions or placement tables are introduced.

## Authentication and first linking

1. Spring Security's Google OIDC client verifies the token. The mapper additionally requires a verified email, issuer, and subject.
2. An existing issuer/subject is reused. A changed email is rejected for trusted reconciliation, not used to transfer identity.
3. For a new identity, any existing account with that email causes a safe conflict. No local password, role, session, or employee association is inherited from a preclaimed account.
4. If there is no account collision, a trusted pre-provisioned employee is matched by verified email (case-insensitively). More than one match or an already-associated employee is a conflict. The explicit association is saved once.
5. Later logins use issuer/subject. They never recreate a removed employee association.
6. ADMIN remains controlled by the configured admin-email allowlist. USER and ADMIN do not themselves confer placement privileges.
7. The verified Google session may set its first BCrypt local password. Subsequent local login resolves the same account and association. Local registration always creates an unlinked USER.

Existing local accounts still log in locally. Pre-existing Google accounts lack the new stable identity fields: their next Google login intentionally fails closed pending trusted reconciliation. This is a compatibility/security tradeoff. Do not populate issuer/subject from an unverified client request. An operator must verify ownership, invalidate prior credentials/sessions and explicitly reconcile the account. No automated recovery or admin UI is included in this phase.

## Current authorization and revocation

Every protected request first checks the authenticated account's current security version. A changed role, changed existing password, explicit revokeSessions(), or missing account invalidates the session and returns 401 SESSION_REVOKED. A stored ADMIN role also requires a bound Google identity and current configured allowlist membership. Configuration changes require application restart; persisted session authorities alone are insufficient.

Placement authorization checks the current account, Google identity binding, employee association, employee record and department ID on every request. It returns false unless the department equals app.security.outreach-department-id (environment OUTREACH_DEPARTMENT_ID). Default 0 denies access. Removing accounts.employee_id or moving the employee to another/null department immediately removes capability from existing sessions (403 on placement access). Ordinary course access remains available. Removing an employee requires clearing its FK association first.

Trusted operators must exclusively manage Employee and Department records and associations. Database access is the administrative process in this phase; public registration cannot manage any of them. Keep employee emails canonical and unique. If an employee is provisioned after initial Google login, an operator must explicitly approve the association after checking the account's verified identity. Logging in again will not auto-link it, to avoid reversing revocation.

## API behavior

GET /api/auth/me preserves email, role, hasLocalPassword and adds canCreatePlacement. The UI capability is informative; server checks remain authoritative.

POST /api/placements has an authorization boundary but no production controller or offer persistence. A permitted request therefore does not create an offer. Tests register a controller only in the test context to prove both HTTP and method authorization. A future placement service must use @PreAuthorize("@outreachAuthorization.canCreatePlacement(authentication)").

Course GET remains ADMIN/USER; course update/delete remains ADMIN-only. Unrecognized /api/** routes deny access. Public CSRF, registration, login and greeting endpoints are explicitly permitted. Browser OAuth routes remain available. Existing cookie sessions, CSRF endpoint/header, OAuth success redirect and logout redirect are preserved; CSRF is not disabled.

Authentication, authorization and CSRF failures use code/message JSON through a common security responder. MVC validation and domain failures use the existing central advice, now including response-status and sanitized integrity conflicts. OAuth failure redirects to /?oauthError=authentication_failed without disclosing provider details; the existing frontend continues to show sign-in. Anonymous mutation requests with missing CSRF may return 403 before authentication; with a valid CSRF token, unauthorized anonymous access returns 401.

## Database and operation

The existing local H2 ddl-auto=update setup is retained. No production database was opened during implementation. backend/sql/phase2-h2.sql is a reviewed manual H2 schema extension for an existing baseline, not an automatic migration. Back up an existing database before deployment. Existing identities require the reconciliation above; security_version defaults to zero for baseline rows. Test databases are recreated automatically.

Set OUTREACH_DEPARTMENT_ID to the ID of the trusted Outreach department. The PowerShell launcher reads it from the ignored .env file; shell users can supply it in their environment. Do not use a department name match or expose this configuration to the frontend.

## Demo and verification

Use synthetic employee records only. A first Google login with the matching verified email links the employee; set a local password using the existing frontend. GET /api/auth/me shows true only for Outreach. Compare with an ordinary USER and an ADMIN without an employee link (false). Clear the association or move the employee while logged in and repeat /me (false). Verify course Admin updates still work, USER updates fail, local login/logout work and missing CSRF fails.

Automated tests cover these paths using synthetic Google claims and the real service/security chain. They do not replace a live Google consent/callback smoke test with the deployment's private credentials. No live OAuth secret is needed by the test suite.
