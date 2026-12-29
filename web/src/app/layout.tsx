import type { Metadata, Viewport } from "next"
import { Geist, Geist_Mono, Newsreader } from "next/font/google"

import { AppProviders } from "@/components/providers/app-providers"
import { GRIOTE_AI } from "@/config/site"

import "./globals.css"

const geist = Geist({ variable: "--font-geist", subsets: ["latin"] })
const geistMono = Geist_Mono({ variable: "--font-geist-mono", subsets: ["latin"] })
const newsreader = Newsreader({
  variable: "--font-newsreader",
  subsets: ["latin"],
  style: ["normal", "italic"],
  axes: ["opsz"],
})

export const metadata: Metadata = {
  title: { default: GRIOTE_AI.name, template: `%s · ${GRIOTE_AI.name}` },
  description: GRIOTE_AI.description,
  applicationName: GRIOTE_AI.name,
  appleWebApp: { capable: true, title: GRIOTE_AI.name, statusBarStyle: "default" },
  icons: { apple: "/apple-touch-icon.png" },
  formatDetection: { telephone: false },
}

export const viewport: Viewport = {
  width: "device-width",
  initialScale: 1,
  // Content may run under the notch; the safe-area utilities keep controls clear of it.
  viewportFit: "cover",
  // The on-screen keyboard shrinks the layout, so the composer stays above it.
  interactiveWidget: "resizes-content",
  themeColor: [
    { media: "(prefers-color-scheme: light)", color: "#fbfaf7" },
    { media: "(prefers-color-scheme: dark)", color: "#141518" },
  ],
}

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="fr" suppressHydrationWarning className={`${geist.variable} ${geistMono.variable} ${newsreader.variable} h-full`}>
      <body className="h-full overflow-hidden">
        <AppProviders>{children}</AppProviders>
      </body>
    </html>
  )
}
