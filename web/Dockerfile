# syntax=docker/dockerfile:1
# Griote AI web. Build: docker build -t griote-ai-web web/
FROM node:22-alpine AS build
WORKDIR /src
RUN corepack enable
COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./
RUN --mount=type=cache,target=/root/.local/share/pnpm/store pnpm install --frozen-lockfile
COPY . .
ARG NEXT_PUBLIC_GRIOTE_ASSISTANT=backend
ENV NEXT_PUBLIC_GRIOTE_ASSISTANT=$NEXT_PUBLIC_GRIOTE_ASSISTANT NEXT_TELEMETRY_DISABLED=1
RUN pnpm build

FROM node:22-alpine
RUN addgroup -S griote && adduser -S griote -G griote
WORKDIR /app
ENV NODE_ENV=production NEXT_TELEMETRY_DISABLED=1 PORT=3000 HOSTNAME=0.0.0.0
COPY --from=build --chown=griote:griote /src/.next/standalone ./
COPY --from=build --chown=griote:griote /src/.next/static ./.next/static
COPY --from=build --chown=griote:griote /src/public ./public
USER griote
EXPOSE 3000
CMD ["node", "server.js"]
