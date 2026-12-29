---
name: griote-ui
description: Rules for building or changing any screen, component or style of Griote AI. Use before touching src/features, src/components, src/app/globals.css or the copy users read, so new UI stays inside the design system (tokens, typography, accent rule, mobile ergonomics, honesty about the preview).
---

# Griote AI UI rules

The full rationale is in `docs/design-system.md` and `docs/design-research.md`; the layers in
`docs/architecture.md`. These are the rules to apply while coding.

## Tokens, never raw values

- Colours come from the tokens of `src/app/globals.css`: `background`, `surface`, `card`,
  `foreground`, `muted-foreground`, `subtle-foreground`, `border`, `border-strong`, `brand`,
  `brand-ink`, `brand-soft`, `success`, `destructive`. No hex in components.
- `brand` (#d9552b) is never used for text on a light background: use `brand-ink`.
- The accent marks only the brand, the preview status and what leads to griote-project.org.
  Anything else stays ink and neutrals.
- Two shadows exist, `shadow-composer` and `shadow-popover`. Separate with hairlines.

## Typography

- `font-sans` (Geist) for the interface and headings inside answers.
- `font-serif` (Newsreader) for the welcome line, answer bodies (`.answer`), suggestion prompts.
- Answer column is at most `max-w-[46rem]`.

## Mobile first

- Below `md`, every control a thumb hits is at least 44px (`size-11`, `h-11`), smaller from `md`
  or `sm` up. `pnpm visual-check` fails otherwise.
- Inputs use `text-base` on mobile (no iOS zoom on focus).
- Bars touching the screen edges use `pt-safe`, `pb-safe` or `pb-safe-3`; heights use `dvh`.
- The composer is docked at the bottom on phones. Enter inserts a line on coarse pointers;
  autofocus only with `(pointer: fine)`.
- Hover styles are fine (Tailwind 4 gates them behind `(hover: hover)`); give touch an
  `active:` state instead.

## Components and data

- Reuse before adding: `Composer`, `TopBar`, `GrioteMark`, `RelatedLinks`, shadcn primitives in
  `components/ui`. Add a primitive with `pnpm dlx shadcn@latest add <name>`.
- Screens read state with `useConversationState()` and act with `useConversationActions()`;
  they never import from `infrastructure`.
- Griote facts (URLs, pages, status) come from `config/site.ts`.
- Hooks reading the URL (`usePathname`, `useParams`) sit under `Suspense`: `cacheComponents` is
  on. No `Date.now()` or `Math.random()` during render.

## Copy

- UI text in French; identifiers and comments in English.
- Short sentences, direct voice, like griote-project.org. Address the user as « vous ».
- Never imply a model is connected or that Griote AI can already answer.

## Motion

Animate only what informs (message in, the G while writing). Nothing on navigation or keyboard
actions. Respect `prefers-reduced-motion`.

## Done means

`pnpm typecheck && pnpm lint && pnpm test && pnpm build`, then the `visual-check` skill, and look
at the screenshots yourself, mobile first.
