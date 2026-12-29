@AGENTS.md

# Griote AI — web

The research assistant of Griote Project (parent platform: `../../griote-Platform`, live at
griote-project.org). Two modes, chosen by `NEXT_PUBLIC_GRIOTE_ASSISTANT`:

- empty (default, what is deployed today): the **preview**. No backend; whatever the question,
  the assistant streams one announcement that says Griote AI is in development.
- `backend`: talks to `../backend` through the server relay `src/app/api/griote` (a BFF: it adds
  the session's JWT from an httpOnly cookie, the browser never sees it). Sign-in goes through
  `src/app/api/session` to the platform's `POST /api/auth/login`; outside production a dev token
  stands in. Answers stream over SSE with sources, resume, stop, regenerate and feedback.

Next.js 16 (App Router, `cacheComponents` on), React 19, TypeScript strict, Tailwind CSS 4,
shadcn/ui on Radix, Lucide, react-markdown. Package manager: pnpm, never npm.

## Commands

| Command | What |
| --- | --- |
| `pnpm dev` | Dev server on :3000 |
| `pnpm typecheck` | Route types, then `tsc` |
| `pnpm lint` | ESLint (Next core web vitals + TypeScript) |
| `pnpm test` | Vitest unit tests (`src/**/*.test.ts`) |
| `pnpm build` | Production build; must pass before a change is done |
| `pnpm visual-check <url>` | Browser flows and screenshots, see the `visual-check` skill |

## Architecture

Layered, dependencies point inward only: `app → features → services → infrastructure → core`.
Read `docs/architecture.md` before changing a layer.

- `src/core/`: pure domain. Entities, `conversationReducer` (the only way state changes; actions
  are plain data), ports `AssistantGateway` and `ConversationRepository`, `streamReply`. No React,
  no browser, no network. Ids and time come from the injected `DomainContext`.
- `src/infrastructure/`: adapters. `createAnnouncementGateway` (the preview's single answer; its
  text is in `announcement-content.ts`), `createBackendGateway` (SSE, resume, stop, rating),
  browser, memory and backend repositories, the session client.
- `src/server/`: server-only helpers of the route handlers (session cookie, dev token).
- `src/services/services.ts`: the composition root, the only place that picks adapters.
  `ServicesProvider` injects them.
- `src/features/`: UI by feature. `conversations/conversations-provider.tsx` holds state and
  actions in two separate contexts; `chat`, `conversation`, `history` are the screens.
- `src/components/`: shared `ui` (shadcn), `brand`, `layout`.
- `src/config/site.ts`: every fact about Griote (URLs, pages, fields, status). Never hard-code one.

## Rules

- Read the `griote-ui` skill before any UI change; `emil-design-eng` for polish and motion
- UI text in French; code, identifiers and comments in English. Comments say why, not what
- No fake API routes, and nothing that implies a model is connected when it is not: the preview
  stays honest, and the backend mode shows what the backend says
- Route handlers are a relay to the backend or the platform, never business logic; tokens stay
  in httpOnly cookies, never in `localStorage` or client code
- Screens depend on `core` interfaces, never on an adapter. New capability = new adapter or new
  `AssistantEvent` variant, not a change to the screens' data flow
- Mobile is a first-class target: 44px touch targets below `md`, `text-base` inputs, safe-area
  utilities (`pt-safe`, `pb-safe`, `pb-safe-3`), `dvh` heights. `visual-check` enforces 44px
- New logic in `core`, `infrastructure` or a pure helper comes with a Vitest test
- A dependency is added only with a reason a reviewer would accept; prefer what is installed
