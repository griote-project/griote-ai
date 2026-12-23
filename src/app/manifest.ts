import type { MetadataRoute } from "next"

import { GRIOTE_AI } from "@/config/site"

export default function manifest(): MetadataRoute.Manifest {
  return {
    name: GRIOTE_AI.name,
    short_name: GRIOTE_AI.name,
    description: GRIOTE_AI.description,
    lang: "fr",
    start_url: "/",
    scope: "/",
    display: "standalone",
    background_color: "#fbfaf7",
    theme_color: "#fbfaf7",
    icons: [
      { src: "/icon-192.png", sizes: "192x192", type: "image/png" },
      { src: "/icon-512.png", sizes: "512x512", type: "image/png" },
      { src: "/icon-maskable-512.png", sizes: "512x512", type: "image/png", purpose: "maskable" },
    ],
  }
}
