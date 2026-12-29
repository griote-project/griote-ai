import { describe, expect, it } from "vitest"

import { buildAnnouncement } from "@/infrastructure/assistant/announcement-content"

import { toPlainText } from "./plain-text"

describe("toPlainText", () => {
  it("removes headings, quotes and bold, and spells out links", () => {
    expect(toPlainText("## Titre\n\n> Citation\n\n**gras** et [site](https://exemple.test)")).toBe(
      "Titre\n\nCitation\n\ngras et site (https://exemple.test)",
    )
  })

  it("gives back the question as it was typed", () => {
    const text = toPlainText(buildAnnouncement("Un [lien](x) # *étoile* ?"))
    expect(text).toContain("« Un [lien](x) # *étoile* ? »")
    expect(text).not.toMatch(/^#/m)
  })
})
