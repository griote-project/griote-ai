import type { UserMessage as UserMessageData } from "@/core/conversation/conversation"

export function UserMessage({ message }: { message: UserMessageData }) {
  return (
    <div className="flex justify-end animate-message-in">
      <p className="max-w-[min(88%,36rem)] rounded-2xl rounded-tr-md bg-secondary px-4 py-2.5 text-[0.9375rem] leading-relaxed whitespace-pre-wrap break-words">
        {message.content}
      </p>
    </div>
  )
}
