# 07 — Frontend (Next.js)

| | |
|---|---|
| **Đọc trước** | [G0.16 Mạng: HTTP, HTTPS, "gõ URL thì chuyện gì xảy ra"](file:///D:/LearningSE/Lessons/gd0-nen-tang/16-mang-may-tinh.md), [ADR-0004](adr/0004-nextjs-rendering.md) |
| **Stack** | Next.js 15 App Router, React 19, TypeScript strict, Tailwind CSS, shadcn/ui (Radix), TanStack Query, Zustand, React Hook Form + Zod, Stripe Elements |

## 1. Bản đồ trang và chiến lược render

Nguyên tắc: **trang càng công khai, càng cần SEO và càng ít thay đổi theo người dùng → càng render sớm (build/ISR)**. Phần cá nhân hóa (giỏ, wishlist, tồn kho realtime) tách thành client component nhỏ.

| Route | Trang | Render | Lý do |
|---|---|---|---|
| `/` | Home | **ISR** (revalidate 300s) | Nội dung campaign đổi theo giờ, cần nhanh |
| `/[category]` ví dụ `/men-shoes` | PLP | **SSR động** (dùng `searchParams`) + cache fetch 60s | Tổ hợp filter vô hạn, vẫn cần SEO cho trang không filter |
| `/p/[slug]/[code]` | PDP | **ISR** (revalidate 600s) + on-demand revalidate khi admin sửa; khối tồn kho/size là **client** fetch | Phần lớn tĩnh; tồn kho thay đổi liên tục |
| `/search?q=` | Kết quả tìm | SSR, `noindex` | — |
| `/cart` | Giỏ | **CSR** | Riêng tư, không SEO |
| `/checkout/*` | Thanh toán | CSR, `noindex` | Riêng tư, Stripe Elements |
| `/account/*` | Tài khoản | CSR, bảo vệ bằng middleware | Riêng tư |
| `/order-tracking` | Tra đơn | CSR | — |
| `/help/*`, `/size-guide` | Nội dung | **SSG** | Gần như không đổi |
| `/admin/*` | Admin | CSR (có thể tách app riêng) | Nội bộ |

## 2. Cấu trúc thư mục

```
frontend/
├── app/
│   ├── (shop)/
│   │   ├── layout.tsx              Header (menu, search, mini-cart), Footer, AnnouncementBar
│   │   ├── page.tsx                Home
│   │   ├── [category]/page.tsx     PLP
│   │   ├── p/[slug]/[code]/page.tsx PDP + generateMetadata
│   │   ├── cart/page.tsx
│   │   └── checkout/…
│   ├── (account)/account/…
│   ├── admin/…
│   ├── api/revalidate/route.ts     On-demand ISR (gọi từ backend khi ProductUpdated)
│   ├── sitemap.ts, robots.ts
│   └── not-found.tsx, error.tsx
├── components/
│   ├── ui/                         Button, Sheet, Dialog… (shadcn)
│   ├── product/                    ProductCard, PriceTag, BadgeList, SizeSelector, ColorSwatches, Gallery
│   ├── plp/                        FilterPanel, SortSelect, AppliedFilters, Pagination
│   └── layout/                     Header, MegaMenu, MiniCart, SearchOverlay
├── lib/
│   ├── api/                        client fetch có retry, types sinh từ OpenAPI
│   ├── filters.ts                  parse/serialize filter ↔ URL
│   └── money.ts                    format tiền
├── stores/                         Zustand: ui (menu mở/đóng), wishlist guest
├── hooks/                          useCart, useWishlist, useStock (TanStack Query)
├── middleware.ts                   bảo vệ /account, /admin
└── tests/ (Playwright e2e)
```

## 3. Quản lý state

| Loại state | Công cụ | Ví dụ |
|---|---|---|
| Server state | **TanStack Query** (client) / `fetch` trong RSC (server) | Giỏ hàng, tồn kho, wishlist |
| URL state | `searchParams` | Filter, sort, page, màu đang chọn trên PDP |
| UI state toàn cục | Zustand | Mega menu, search overlay, mini-cart drawer |
| Form state | React Hook Form + Zod | Địa chỉ, đăng ký |

Thêm vào giỏ dùng **optimistic update**: tăng số ở mini-cart ngay, rollback + toast nếu API trả `OUT_OF_STOCK`.

## 4. Component quan trọng (từ quan sát OBS)

| Component | Hành vi | OBS |
|---|---|---|
| `ProductCard` | Ảnh (hover đổi ảnh thứ 2), wishlist toggle, giá/giá sale/% giảm, "N colors", badge, rating | 09–13 |
| `FilterPanel` | Desktop: sidebar áp dụng ngay; Mobile: sheet, "Applied filters" + "Clear all", nút "Show N items" | 05–07 |
| `SizeSelector` | Lưới size; size hết hàng bị gạch, không chọn được; thông báo "Only a few sizes left"; bắt buộc chọn trước khi Add to Bag | 18 |
| `ColorSwatches` | Đổi colorway → đổi URL (`/p/slug/CODE`), không reload toàn trang | 15 |
| `PriceTag` | Một nguồn format tiền duy nhất | 09 |
| `MiniCart` | Client component riêng trong header, cập nhật sau mutation | 02, 25 |
| `AnnouncementBar` | Xoay vòng thông điệp, cấu hình từ CMS/admin | 01 |

## 5. Gọi API

- **Server Components** gọi backend trực tiếp qua mạng nội bộ (`API_INTERNAL_URL`), có `next: { revalidate, tags }`.
- **Client** gọi qua cùng domain `/api/v1/*` (reverse proxy) để cookie HttpOnly hoạt động và tránh CORS.
- Access token giữ **trong bộ nhớ** (không localStorage); hết hạn → gọi `/auth/refresh` (cookie) tự động một lần rồi retry.
- Types sinh từ OpenAPI: `pnpm gen:api`.

## 6. SEO (NFR-SEO-01)

- `generateMetadata` cho PLP/PDP: title, description, `canonical` (bỏ tham số filter/sort khỏi canonical), Open Graph image.
- JSON-LD `Product` + `Offer` (giá, availability) + `AggregateRating`; `BreadcrumbList`.
- `sitemap.ts` sinh từ API (category + product đã publish).
- URL thân thiện, ổn định. Đổi slug → 301 redirect.

## 7. Hiệu năng (NFR-PERF-03)

- `next/image` với ảnh WebP/AVIF, `sizes` đúng theo lưới, ảnh đầu tiên `priority` (LCP).
- Font qua `next/font` (tự host, không layout shift).
- Giữ JS client nhỏ: mặc định Server Component; chỉ thêm `"use client"` cho phần tương tác.
- Đặt kích thước cố định cho ảnh/khung để CLS < 0.1.
- Lighthouse CI trong pipeline, fail nếu điểm Performance < 85 trên PLP/PDP.

## 8. Truy cập (NFR-A11Y-01)

- Mọi control dùng được bằng bàn phím; carousel có nút và hỗ trợ phím mũi tên (giống "Use left and right arrow keys…" quan sát được).
- `aria-label` cho icon button (wishlist, bag, search); size hết hàng có `aria-disabled` và mô tả "hết hàng".
- Kiểm tra tự động bằng `@axe-core/playwright` trên luồng mua hàng.

## 9. Thiết kế giao diện

- **Không sao chép** logo, font, hình ảnh của adidas. Tự xây design system đơn giản: màu trung tính đen/trắng, 1 màu nhấn, typography đậm cho tiêu đề (phong cách "sporty" chung).
- Design tokens (màu, spacing, radius) định nghĩa ở `tailwind.config.ts` và CSS variables, hỗ trợ dark mode (tùy chọn).
- Mobile-first: quan sát cho thấy adidas tối ưu mobile (filter dạng sheet, header gọn).

## 10. Kiểm thử frontend

| Loại | Công cụ | Ví dụ |
|---|---|---|
| Unit | Vitest | `filters.ts` parse/serialize, `money.ts` |
| Component | Testing Library | `SizeSelector` không cho chọn size hết hàng |
| E2E | Playwright | Luồng guest: PLP → lọc size → PDP → Add to Bag → Checkout (Stripe test card) |
| Visual (tùy chọn) | Playwright screenshot | Card, PDP |
