# Phase 6 readiness and reproducible setup

Updated 8 December 2026. Audited application source: `6bae74227fd04159eea2478ae826d8c4fe94f9c7`.
This documentation refresh changes no application source, authentication, tests or schema.
The application includes Placement Add Offer and the read-only View Offers tab.

**Conditionally ready for the viva:** all automated checks pass. On 8 December 2026, the user verified the Outreach Google-login flow in Safari: `/api/auth/me` returned `canCreatePlacement: true`, offer submission returned HTTP 201, and a separate `GET /api/placements/2` retrieved the saved offer. This is user-confirmed manual evidence, not an automated browser observation. Separate Admin and Normal User Google-login demonstrations are **not yet verified**.
Complete the remaining separate-account checks in `viva-guide.md` before claiming
full Google Admin/Normal User demo verification. Historical synthetic live/browser
and fresh-clone evidence below remains tied to its original 6 December baseline.

## Results and deliverables

| Requirement | Evidence and status |
| --- | --- |
| Working frontend/backend | Real Java 21 packaged backend + Node 24 Vite, isolated H2; all 34 live HTTP scenarios passed, including restart persistence. `evidence/phase6-live.json` |
| Real browser integration | Headless Chrome, actual React form and live server responses: validation, restricted/unrestricted creation, logout, role-gated navigation pass. `evidence/phase6-browser.json`, `evidence/phase6-browser-success.png` |
| Backend regression | 179 tests, zero failures/errors/skips; `mvn -B verify` and JAR packaging passed in the audited working tree on 8 December. The historical fresh-clone run used the older baseline. Includes all nine filter cardinality combinations, SQL/JPA upgrade consistency, OAuth linking/session regressions, course authorization and transactional failures. |
| Frontend regression | 92 tests passed; Vite production build and Oxlint passed in the audited working tree on 8 December. |
| Fresh clone | Cloned private origin into a new temporary folder at c308a8b; npm ci, tests/build/lint, Maven package and a second full live HTTP/SQL run passed. `evidence/phase6-fresh-clone.json`. Phase 6 runner/fixture supplied from this checkout; application source/dependencies built in clone. |
| Google OAuth/RBAC | Token/identity/session behavior covered by automated tests; live initiation redirect/callback correct with dummy configuration. Outreach Google login, capability, HTTP 201 and offer read-back manually verified by the user on 8 December. Separate Admin and Normal User Google-login demonstrations NOT YET VERIFIED. See `evidence/final-manual-oauth.json`. |
| Database deliverable | `../output/pdf/academic-erp-placement-database-design.pdf`: conceptual classes, cardinalities, ORM, actual CREATE/ALTER/INSERT SQL and upgrade notes. |
| Happy/error-path demo | `phase6-exception-matrix.md`: exact executed payloads, status codes, SQL rows and rollback counts. |
| Individual viva | `viva-guide.md`: 17 oral answers, source pointers and manual Google checklist. |
| Demo safety | Runner accepts no DB URL, allocates a new private temporary directory, uses generated local passwords, refuses occupied server ports and terminates only its own processes. Test INSERT data is not in main resources. No real project DB was opened. |
| Repository hygiene | Tracked/untracked text scanned for known Google/GitHub/AWS credentials and private keys with no findings; .env, local DB, dependencies and build output ignore rules verified. PDF and screenshot reviewed. |

## Fresh checkout: macOS/Linux

Requires Java 21, Node 24 (tested 24.22.1), Python 3 for the optional demo tools, and
access to the existing private repository. Set JAVA_HOME to your Java 21 installation;
ensure `java -version` and `node --version` show the intended versions.

```sh
git clone https://github.com/sakshambharadwaj/academic-erp-placement-offer.git
cd academic-erp-placement-offer
npm --prefix frontend ci
npm --prefix frontend test
npm --prefix frontend run build
npm --prefix frontend run lint
sh backend/mvnw -B -ntp -f backend/pom.xml package
```

Maven wrapper downloads dependencies according to pom.xml. npm uses package-lock.json.
The verification environment used a temporary Maven cache (`MAVEN_USER_HOME=/tmp/esd-maven`,
`-Dmaven.repo.local=/tmp/esd-maven/repository`) and explicit Homebrew Java21/Node24 paths.
No runtime secrets are needed for the test suite. The PowerShell setup remains in README.

For real Google login, securely set GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET in the
backend process environment, plus ADMIN_EMAILS and OUTREACH_DEPARTMENT_ID. Set the Google
web client's callback to `http://localhost:5173/login/oauth2/code/google`. On macOS/Linux
the Java process does **not** automatically load backend/.env; use your local secret
manager/environment. The PowerShell launcher loads its ignored .env. Never put secrets
in commands committed to documentation, terminal screenshots or Git.

In separate terminals, from the repository root:

```sh
# cd backend makes the default relative H2 path backend/data (ignored).
(cd backend && java -jar target/backend-0.0.1-SNAPSHOT.jar)
npm --prefix frontend run dev
```

Use an explicit fresh demo SPRING_DATASOURCE_URL when preparing a demonstration;
do not point tests at your real DB. The existing application seeds course demo data
when the catalog has fewer than 25 rows; a restart can therefore replenish demo
courses. Placement master data and Employee links are never publicly self-provisioned.

## Repeat the isolated live checks

Build the application first. Create a tooling venv outside the repository:

```sh
python3 -m venv /tmp/erp-viva-tools
/tmp/erp-viva-tools/bin/pip install bcrypt reportlab pypdf
/tmp/erp-viva-tools/bin/python scripts/verify_live.py \
  --java "$JAVA_HOME/bin/java" \
  --node-bin "$(dirname "$(command -v node)")" \
  --h2-jar "$HOME/.m2/repository/com/h2database/h2/2.5.252/h2-2.5.252.jar" \
  --evidence /tmp/erp-live-evidence.json --hold
```

Adjust the H2 jar path if Maven uses a custom local repository. Ports 8080 and 5173
must be free. The runner discards inherited Spring/Java option overrides and sets all demo identity/OAuth/DB configuration itself; Google
values are explicit dummy placeholders and no real OAuth request is followed.
`--hold` keeps servers alive for up to 30 minutes for the browser check. Without it,
servers stop after tests. The printed private runtime directory contains generated
local-demo login and database credentials. Do not share or commit that directory.

For optional browser verification, install playwright-core into a temporary directory;
Chrome must be installed. Pass the printed runtime directory as the second argument:

```sh
npm install --prefix /tmp/erp-viva-browser playwright-core
node scripts/verify_browser.cjs \
  /tmp/erp-viva-browser/node_modules/playwright-core \
  /path/to/printed/private-runtime-directory /tmp/erp-browser-evidence
# End the held servers:
touch /path/to/printed/private-runtime-directory/STOP
```

The browser runner creates an independent headless Chrome profile, signs in only with
synthetic accounts and never uses personal browser storage. Dependency versions for
optional tooling are separate from application lockfiles; the captured evidence
records the executed application commit.

To rebuild the PDF from repository SQL and documented mappings:

```sh
/tmp/erp-viva-tools/bin/python scripts/build_database_pdf.py
```

## Schema and deployment boundaries

SQL/JPA compatibility is exercised by PlacementSqlUpgradeTests: known legacy schema,
Phase 2 extension, Phase 3 CREATE then ALTER, Hibernate validation and fixtures;
legacy account/course records survive. Checks, uniqueness, FKs and repeated ALTER
are tested; repeated CREATE fails intentionally. Consult `phase-3-persistence.md`
before touching any existing DB. Back up and inspect it first. Do not rerun CREATE
against Hibernate-created tables; do not apply synthetic INSERT fixtures to real data.
Deploy with explicit reviewed SQL and ddl-auto=validate; development update is not a
migration strategy. H2 DDL may auto-commit and constraint names alone do not prove definitions.

Remaining assumptions: grade scale unspecified (technical DECIMAL(19,6)); filter XOR
semantics are the documented minimal implementation for independent selections;
trusted employee provisioning/reconciliation remains an operator process. There is
no employee-management UI, eligibility evaluator or offer edit/delete in this scope.

View Offers is covered by the current list authorization, empty/restricted/unrestricted display and creation-regression tests.

The executed regression command/results summary is also stored in `evidence/phase6-regression.json`.
All runner-owned servers were stopped after verification. The PDF was rendered and every page visually reviewed; Poppler was unavailable, so PyMuPDF was used for the page previews.
