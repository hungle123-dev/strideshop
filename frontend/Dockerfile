# syntax=docker/dockerfile:1
# Image frontend (INF-08, M5 plan D-2). Build từ gốc frontend/:
#   docker build -t strideshop-frontend:local frontend
# Không có giá trị nào của môi trường bị ghi vào lúc build: địa chỉ backend (API_INTERNAL_URL),
# SITE_URL và STRIPE_PUBLISHABLE_KEY đọc lúc chạy, nên một image dùng cho mọi môi trường.
# /api/v1/* của trình duyệt do nginx chuyển thẳng tới backend (D-3); rewrite trong next.config.ts
# chỉ dùng khi chạy `pnpm dev` trên máy dev.

# ── Stage 1: cài thư viện ───────────────────────────────────────────────
FROM node:22-alpine AS deps
RUN corepack enable
WORKDIR /app
# Chỉ file khai báo thư viện: đổi code không phải cài lại. --ignore-scripts bỏ postinstall, vì nó
# ghi kiểu API vào src/ mà stage này chưa có; stage sau chạy lại bằng `pnpm gen:api`.
COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./
RUN --mount=type=cache,id=pnpm-store,target=/root/.local/share/pnpm/store \
    pnpm install --frozen-lockfile --ignore-scripts

# ── Stage 2: build ──────────────────────────────────────────────────────
FROM deps AS build
COPY . .
ENV NEXT_TELEMETRY_DISABLED=1
# Kiểu API sinh từ openapi.json đã commit (không cần backend). Không gọi backend lúc build: dữ liệu
# lấy khi có request (như job frontend ở CI).
# public/ chưa có file nào, mà git không giữ thư mục trống: bản checkout sạch (CI) không có nó,
# nên tạo ở đây để stage sau chép được.
RUN mkdir -p public && pnpm gen:api && pnpm build

# ── Stage 3: runtime ────────────────────────────────────────────────────
# output: 'standalone' chỉ kèm đúng thư viện server.js cần; file tĩnh phải tự chép vào.
FROM node:22-alpine AS runtime
# Lúc chạy chỉ cần `node`. npm, corepack, yarn có sẵn trong base image mang theo lỗ hổng (tar,
# cross-spawn… mà Trivy chặn ở INF-09) và không bao giờ được gọi: xóa đi. Nâng gói Alpine như backend.
RUN apk upgrade --no-cache \
 && rm -rf /usr/local/lib/node_modules/npm /usr/local/lib/node_modules/corepack /opt/yarn-* \
           /usr/local/bin/npm /usr/local/bin/npx /usr/local/bin/corepack /usr/local/bin/yarn /usr/local/bin/yarnpkg
WORKDIR /app
ENV NODE_ENV=production \
    NEXT_TELEMETRY_DISABLED=1 \
    PORT=3000 \
    HOSTNAME=0.0.0.0

# User `node` có sẵn trong image. Chỉ .next/ cần ghi được (cache của trang lúc chạy).
COPY --from=build --chown=node:node /app/.next/standalone ./
COPY --from=build --chown=node:node /app/.next/static ./.next/static
COPY --from=build --chown=node:node /app/public ./public
USER node
EXPOSE 3000

# robots.txt: rẻ, không gọi backend; chỉ hỏi server Node còn trả lời không.
HEALTHCHECK --interval=15s --timeout=3s --start-period=30s --retries=3 \
  CMD wget -q -O /dev/null "http://127.0.0.1:${PORT}/robots.txt" || exit 1

CMD ["node", "server.js"]
