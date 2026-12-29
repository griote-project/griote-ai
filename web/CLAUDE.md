@AGENTS.md

# Griote AI — web

The research assistant of Griote Project (parent platform: `../../griote-Platform`, live at
griote-project.org). This is a **frontend-only preview**: no backend, no model, no connection
to the Griote API. Whatever the question, the assistant streams one announcement that presents
Griote Project and says Griote AI is in development. The UI says so too.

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
- `src/infrastructure/`: adapters. `createAnnouncementGateway` (today's single answer; its text
  is in `announcement-content.ts`), browser and memory repositories.
- `src/services/services.ts`: the composition root, the only place that picks adapters.
  `ServicesProvider` injects them.
- `src/features/`: UI by feature. `conversations/conversations-provider.tsx` holds state and
  actions in two separate contexts; `chat`, `conversation`, `history` are the screens.
- `src/components/`: shared `ui` (shadcn), `brand`, `layout`.
- `src/config/site.ts`: every fact about Griote (URLs, pages, fields, status). Never hard-code one.

## Rules

- Read the `griote-ui` skill before any UI change; `emil-design-eng` for polish and motion
- UI text in French; code, identifiers and comments in English. Comments say why, not what
- Do not add a backend, fake API routes, or anything that implies a model is connected
- Screens depend on `core` interfaces, never on an adapter. New capability = new adapter or new
  `AssistantEvent` variant, not a change to the screens' data flow
- Mobile is a first-class target: 44px touch targets below `md`, `text-base` inputs, safe-area
  utilities (`pt-safe`, `pb-safe`, `pb-safe-3`), `dvh` heights. `visual-check` enforces 44px
- New logic in `core`, `infrastructure` or a pure helper comes with a Vitest test
- A dependency is added only with a reason a reviewer would accept; prefer what is installed
