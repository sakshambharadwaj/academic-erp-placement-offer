# Phase 5: React Placement Add Offer

## Interface and navigation

The existing authenticated shell now has Courses and, only when /api/auth/me returns
canCreatePlacement === true, Create placement offer navigation. ADMIN/USER roles
are not used to infer this capability. The form is not mounted for other accounts.
Existing course state, Admin edit/delete controls, login/register, Google entry,
password setup and logout are retained. Navigation and logout are disabled while
an offer is being submitted; the backend remains authoritative for every request.

The interface uses the existing white/blue ERP styling, a responsive card and three
sections: Offer details, Eligibility, and Grade and intake. Eligibility is displayed
as two independent checkbox panels with selected counts and Clear selection actions.
Native controls provide keyboard support without Ctrl/Command multi-select gestures.
At narrow widths, the panels, summary and action buttons stack vertically. Labels,
required markers, linked field errors, visible focus indicators and live status/error
announcements are included. Description text is always rendered through React text
nodes, never raw HTML.

A successful POST replaces the form with a confirmation card containing the saved
Placement ID, organisation, profile, description, intake, grade and both restriction
sets from the server response. Empty dimensions are explicitly labelled unrestricted;
null grade is labelled No minimum grade. Create another offer is an explicit action
that resets the fields and reloads reference data. Nothing automatically resubmits.

## API and exact numbers

api/client.js extracts the existing credential-bearing CSRF helper and adds structured
ApiError handling. Existing login/course/password flows reuse that helper. The new
api/placements.js module loads all three protected option endpoints and posts once to
/api/placements after fetching a fresh CSRF token. There is no automatic POST retry.

Reference DTO fields follow Phase 4: organisations use id/name; domains use id/label;
specialisations use id/code/name. State keeps IDs as exact strings, but request JSON
contains numeric IDs and arrays. lossless-json also preserves the full DECIMAL(19,6)
minimum-grade value; converting it through Number could silently round valid values.
The optional blank grade becomes JSON null. Successful response numbers are likewise
preserved exactly for display. No backend or schema change is needed.

All reference loads run in an effect with AbortController cleanup. Failed responses
never become empty successful lists. A loading/error state blocks submission; failed
loads have a retry action. A successful empty organisation list explains why creation
is unavailable. Successful empty eligibility lists represent unrestricted dimensions.
Reloading reference data retains the draft and selections; stale selected IDs must
be cleared or updated before submission.

## Validation and errors

Client validation mirrors the Phase 4 input limits: organisation required; nonblank
profile <=150 UTF-16 code units and description <=5,000; intake an integer from 1
through 2,147,483,647; optional ordinary decimal grade with <=13 integer and <=6
fractional digits, with no invented academic range. Scientific notation, fractional
intake and nonnumeric input are rejected. Empty selection arrays are legitimate;
selection IDs must be distinct and refer to loaded options. Server validation remains
mandatory and fieldErrors are shown beside the corresponding control (including
indexed array error paths).

* Validation, missing-reference, conflict, server and CSRF errors retain the draft.
* CSRF_INVALID asks the user to submit again explicitly; that attempt fetches a new
  token. It is not treated as loss of Outreach permission.
* 401 removes the form and returns to the existing sign-in screen. A draft snapshot
  is kept only in application memory and restored only after the same email account
  signs in and has the capability. It is never written to local/session storage.
* Other 403 responses remove the form and placement navigation, return to Courses,
  and explain that Outreach access is unavailable. The same-account draft snapshot
  may be restored after the administrator restores access and the user refreshes.
* Explicit logout clears the draft snapshot. Browser reloads, Google redirect-based
  reauthentication, and closing the tab lose this in-memory draft. Switching away
  from an unfinished form also unmounts it; normal navigation does not persist drafts.
* An ambiguous POST network failure or unreadable success confirmation pauses further
  submission and explains that the offer may already exist. The user must verify the
  result with Outreach before starting a new offer. This UI guard is not a server-side
  idempotency guarantee across tabs or deliberate new submissions.

A synchronous in-flight guard plus disabled buttons prevent duplicate clicks before
React's next render. Form state stays local; the shell only holds the failed-auth
snapshot needed for secure same-account restoration.

## Tests and verification

The final audit on 8 December 2026 (application `6bae742`) passed 92 frontend tests, including View Offers and creation regression. They cover the actual API client and rendered components: capability
navigation, exact Long/decimal JSON, all nine selection combinations, clearing and
keyboard selection, loading/empty/failure/retry/abort states, field validation, server
fieldErrors, 401/403/CSRF handling, conflicts, unknown outcomes, duplicate-submit
prevention, server-response confirmation, text escaping and same/different-account
draft restoration. Existing local login, registration, logout, Google entry link,
User read-only courses and Admin course update/delete are regression tested.

The full 179 backend tests and JAR build also passed. Frontend build
and Oxlint passed. Test fixtures use synthetic responses; no production master data
or live credentials were used. Node engine requirements now reflect the installed
Vitest/jsdom versions (Node 24.15+ recommended; Node 22.22.2+ also supported).

On 8 December 2026, the user verified the Outreach Google-login flow in Safari: `/api/auth/me` returned `canCreatePlacement: true`, offer submission returned HTTP 201, and a separate `GET /api/placements/2` retrieved the saved offer. This is user-confirmed manual evidence, not an automated browser observation. Separate Admin and Normal User Google-login demonstrations are **not yet verified**.

Narrow/mobile layouts and keyboard/screen-reader behavior still need manual checks
in the target browser; automated jsdom tests do not establish those results.
