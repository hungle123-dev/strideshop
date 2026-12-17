# ADR-0009: Frontend chia theo module nghiệp vụ, khuôn thư mục cố định

- Trạng thái: Accepted
- Ngày: 2026-12-11
- Liên quan: [07 §2](../07-frontend.md#2-cấu-trúc-thư-mục), [ADR-0001](0001-modular-monolith.md), [ADR-0007](0007-lean-hexagonal-style.md), [ADR-0008](0008-search-read-model.md), M2 (WEB-09)

## Bối cảnh
- Bản đầu của M2 chia frontend theo **loại file**: `components/{plp,product,layout,cart}`, `lib/`, `hooks/`. Phần lọc PLP nằm rải ở 5 chỗ, phần giỏ ở 3 chỗ; sửa một tính năng phải đi lục khắp repo.
- Có nhiều thứ viết cứng: URL `/p/...` ghép tay ở 4 nơi, giá trị lọc và nhãn nằm trong component, giới hạn 5 sản phẩm chép từ backend, câu chữ giao diện viết thẳng trong JSX.
- Tên file trộn ba kiểu (PascalCase, kebab-case, camelCase); test nằm lẫn với code; `p`, `plp`, `pdp` là biệt ngữ.
- Không có luật nào chặn import sai chiều, trong khi backend có ArchUnit.
- Route `[category]` đặt ở gốc thì sẽ chiếm mọi URL một tầng (đụng `/account`, `/checkout` sau này).

## Các lựa chọn đã cân nhắc
1. **Giữ chia theo loại file, chỉ dọn tên** — (+) ít thay đổi. (−) vẫn rải rác theo tính năng, không có ranh giới.
2. **Feature-sliced design đầy đủ** (`entities/`, `features/`, `widgets/`, `pages/`) — (+) chuẩn rõ. (−) quá nhiều tầng cho shop cỡ này; trùng vai với App Router.
3. **Feature theo module backend, khuôn thư mục cố định** — (+) một khái niệm (module) cho cả hai phía; mỗi feature cùng một hình dạng; ranh giới kiểm bằng ESLint. (−) phải dời gần hết file của M2.

## Quyết định
Chọn (3).

```
frontend/
├── src/
│   ├── app/          chỉ routing: page/layout/route vài dòng, gọi vào features
│   ├── features/     catalog · search · cart · devseed  (trùng tên module backend)
│   │   └── <module>/
│   │       ├── api/          <module>.server.ts (fetch có 'use cache', chạy ở server) · <module>.client.ts (gọi từ trình duyệt)
│   │       ├── components/
│   │       ├── hooks/
│   │       ├── lib/          mọi thứ không phải React: logic thuần, type, hằng số cấu hình
│   │       ├── __tests__/
│   │       ├── index.ts      public API dùng được ở client
│   │       └── server.ts     public API chỉ chạy ở server
│   └── shared/
│       ├── ui/          shadcn
│       ├── components/  breadcrumb, json-ld, price-tag (không biết nghiệp vụ)
│       ├── lib/         api-client, api-types, money, routes, site, structured-data, utils
│       └── i18n/        vi.ts — câu chữ giao diện
└── tests/            setup Vitest, helper render (E2E ở e2e/ gốc repo, QA-02)
```

- **Phân module như backend:** `catalog` gồm danh mục (menu, banner, lối vào) và PDP; `search` gồm PLP, bộ lọc ↔ URL, thẻ sản phẩm (read model ADR-0008), "Hàng mới"; `cart` là giỏ; `devseed` là ảnh giữ chỗ cho dữ liệu seed.
- **Chiều phụ thuộc** `app → features → shared`. Feature dùng feature khác chỉ qua `index.ts`/`server.ts`; riêng `app` dùng thêm `admin.ts` (màn hình quản trị, WEB-15) để trang của khách không tải code admin. `shared` không import `features`/`app`. ESLint `no-restricted-imports` kiểm tra (vai trò như `ArchitectureTest`).
- **Tên file kebab-case.** Hậu tố chỉ có `.server.ts`, `.client.ts`, `.test.ts(x)`. Test unit/component nằm trong `__tests__/` của module.
- **Không viết cứng:**
  - mọi URL dựng qua `shared/lib/routes.ts` (`/categories/{slug}`, `/products/{slug}/{code}`, `/cart`);
  - giá trị lọc, màu chấm, khoảng giá ở `search/lib/search-config.ts`;
  - câu chữ ở `shared/i18n/vi.ts`;
  - giới hạn số lượng mỗi dòng giỏ do API trả (`maxQuantityPerLine`).
- **i18n:** từ điển có kiểu, không dùng thư viện. Khi cần đa ngôn ngữ thì thay bằng next-intl và giữ nguyên khóa.

## Hệ quả
(+) Sửa một tính năng chỉ chạm một thư mục. Đổi URL chỉ sửa một file. Import sai chiều làm CI đỏ. Người đọc backend nhận ra ngay module ở frontend.
(−) URL đổi so với bản M2 đầu (`/p/...` → `/products/...`, `/{slug}` → `/categories/{slug}`). Chưa có người dùng thật nên không cần redirect.
(−) Khuôn thư mục chặt hơn mức cần cho vài module nhỏ: `devseed` chỉ có `lib`.
Xem lại khi: thêm `admin` (có thể tách app riêng) hoặc khi một module frontend không còn khớp module backend.
