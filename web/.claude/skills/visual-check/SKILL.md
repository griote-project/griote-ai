---
name: visual-check
description: Check Griote AI in a real browser after a UI change — screenshots at desktop, tablet and mobile widths, light and dark, the main flows, console errors, horizontal overflow and mobile touch targets. Use before calling any UI work done.
---

# Visual check

`scripts/visual-check.mjs` drives the installed Google Chrome through Playwright
(`channel: "chrome"`, no browser download). It clears and refills `docs/screenshots/`, and exits
non-zero on a console error, a failed request, a horizontal overflow, or a control smaller than
44px on the mobile viewport.

## Flows covered

On desktop (light and dark), tablet and mobile: home; ask a question; the answer while it is
written (`aria-busy`); start and end of the finished answer with its links; reload, history
still there. Mobile also opens the drawer. Desktop light also copies the answer (plain text, no
Markdown), deletes the conversation through the dialog, opens an unknown conversation and
collapses the sidebar.

## Steps

1. Use a production build, which has real timings and no dev overlay:

   ```bash
   pnpm build && pnpm start --port 3200
   ```

2. In another shell:

   ```bash
   pnpm visual-check http://localhost:3200
   ```

3. Open the screenshots that cover what you changed and look at them, mobile first: spacing,
   truncation, contrast, what sits under the thumb. A passing script proves there are no errors,
   not that the screen looks right.
4. When adding a flow, add its steps to the script so the next check covers it.

## Known noise

A hydration warning about an unknown attribute on `<body>` in your own Chrome comes from a
browser extension, not from the app. The script runs a clean profile, so it does not see it.
