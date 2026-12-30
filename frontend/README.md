# Applicant portal

React 19, TypeScript and Vite 8. Use Node.js 22.13+ on the 22 line or Node 24, and npm. From this directory:

```sh
npm ci
npm run dev
```

Open http://localhost:5173. [Vite](vite.config.ts) proxies browser requests under `/api` to `http://localhost:8080`. Run the [backend](../backend/README.md) and follow the [model setup](../ml-service/README.md) for automated offers. Built assets need a web server with equivalent API forwarding. The Vite development proxy runs only during development.

## Follow a session

- [App.tsx](src/App.tsx) chooses screens in React state. Registration signs the owner in. Home loads account summaries, then offers Start or Continue. My Applications reuses application history and opens the selected draft, result or issued record.
- [The API client](src/api/proposalApi.ts) sends JSON through Fetch. The bearer JWT and account details can survive reload in tab-scoped `sessionStorage`. Logout clears client state and cancels obsolete operations. An expired session requires sign-in. The application reference comes from the owner’s list and travels in a header.
- [Form sections](src/components/form/) use [client validation](src/validation/) for immediate feedback. Java authoritatively validates the submission. The [polling hook](src/hooks/useUnderwritingPolling.ts) reads pending work until an outcome appears.
- [My Policies](src/components/MyPolicies.tsx) fetches summaries on entry, then loads only the selected contract. Back reuses that list. Leaving cancels outstanding reads. [Issued terms](src/components/insurance/IssuedPolicySummary.tsx) are shared with the issuance result.

Run `npm run lint` and `npm run build` for ESLint, TypeScript and the production bundle in `dist/`. See the [manual walkthrough](../docs/testing.md) and [access requirements](../specs/02-application-access.md).
