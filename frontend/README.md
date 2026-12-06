# Academic ERP frontend

React 19 + Vite, integrated with the Spring Boot session-authenticated APIs. Existing
course update/delete and local/Google sign-in remain available. Verified Outreach
accounts also see Create placement offer when /api/auth/me grants the capability.

Use Node 24.15+ (tested with 24.22.1) or Node 22.22.2+ and npm:

```sh
npm ci
npm run dev
npm test
npm run build
npm run lint
```

Vite uses port 5173 and proxies /api, /oauth2, /login and /logout to port 8080.
Start the backend with the configuration described in the repository README.
Never put OAuth secrets in frontend configuration or VITE_* variables.

Tests use Vitest, React Testing Library and jsdom with synthetic API responses.
They do not require OAuth secrets or production master records. lossless-json
preserves Java Long identifiers and BigDecimal grades as numeric JSON values without
rounding through JavaScript Number. See ../docs/phase-5-frontend.md for behavior,
validation, test coverage and manual browser checks.
