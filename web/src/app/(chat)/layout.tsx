import { AppShell } from "@/components/layout/app-shell"

export default function ChatLayout({ children }: LayoutProps<"/">) {
  return <AppShell>{children}</AppShell>
}
