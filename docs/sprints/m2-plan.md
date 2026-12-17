# Kế hoạch M2 — Frontend shop

| | |
|---|---|
| **Mục tiêu M2** | Khách duyệt được cửa hàng trên web và thêm vào giỏ: Home, menu danh mục, PLP (lọc/sắp xếp/phân trang đồng bộ URL), PDP (chọn màu, chọn size), mini-cart và trang Cart; backend có Cart API cho guest |
| **Lịch** | 3 sprint × 2 tuần (Sprint 7–9, ~25 giờ/sprint). Roadmap ghi 2 sprint; backlog ước lượng lại là 42 SP lõi + 5 SP co giãn nên cần 3, giống M1 (xem §3, §7) |
| **Velocity dùng để lập kế hoạch** | 12–14 SP/sprint theo thực tế M1 (15/13/14). Frontend là phần mới nên SP kém chắc hơn; có đường cắt ở §7 |
| **Phiên bản** | backend `0.3.0-SNAPSHOT`, frontend `0.3.0` → tag `v0.3.0` khi xong M2 |
| **Trạng thái** | ✅ Xong — `v0.3.0` (2026-12-11) |

## 1. Tiêu chí hoàn thành M2 (Exit criteria)

- [x] Chạy local: `docker compose up` + backend (`local,seed`) + `pnpm dev` → đi hết luồng: menu → PLP → lọc → PDP → đổi màu → chọn size → Add to Bag → mini-cart tăng → trang Cart sửa số lượng/xóa dòng.
- [x] PLP: lọc, sắp xếp, trang nằm trên URL; chia sẻ link và back/forward ra đúng kết quả (FR-SRCH-04).
- [x] PLP và PDP render HTML ở server (xem nguồn trang thấy tên sản phẩm), có title/description/canonical (phần đầu NFR-SEO-01).
- [x] PDP: size hết hàng bị gạch và không chọn được; chưa chọn size thì không thêm vào giỏ (FR-CART-02).
- [x] Cart API cho guest: cookie HttpOnly `cart_id` 30 ngày (FR-CART-03), 1–5 đơn vị mỗi SKU (FR-CART-01, BD-03), `GET /cart/count` (FR-CART-06); lỗi theo problem+json; IT trên PostgreSQL thật.
- [x] CI frontend (lint, typecheck, Vitest, build) xanh song song CI backend; coverage/mutation backend giữ ngưỡng M1.
- [x] Test frontend: unit cho `filters.ts` (URL ↔ bộ lọc) và `money.ts`; component test `SizeSelector`, `ProductCard`.
- [x] Đo Lighthouse (mobile) cho PLP và PDP, ghi số vào `docs/perf/web-vitals.md` làm mốc cho NFR-PERF-03 (chưa chặn CI — gate ở M5).
- [x] Ma trận truy vết [02 §8](../02-srs.md#8-ma-trận-truy-vết-mẫu): FR-SRCH-04, FR-CART-01..03, FR-CART-06 mức *Đầy đủ*.
- [x] Tag `v0.3.0`, CHANGELOG, retro M2.

## 2. Quyết định cần chốt đầu M2

| # | Câu hỏi | Đề xuất | Ghi ở |
|---|---|---|---|
| D-1 ✅ | Next.js 15 (docs/07 đang ghi) hay bản mới hơn? | **Bản ổn định mới nhất** lúc làm WEB-01, như cách chọn Spring Boot ở M1. Kiểm tra shadcn/ui, TanStack Query, Tailwind 4 tương thích rồi mới chốt | 07 (WEB-01) |
| D-2 ✅ | Theo T-Pro-FE tới đâu? T-Pro-FE là SPA Vite + Mantine cho ERP nội bộ | **Giữ Next.js + shadcn/ui** (shop cần SSR cho SEO, [ADR-0004](../adr/0004-nextjs-rendering.md); giao diện bán hàng tự thiết kế, Mantine mang dáng ERP). **Mượn từ T-Pro-FE** những gì trùng: TanStack Query, Zustand, React Hook Form, Tailwind 4, Vitest + Testing Library, ESLint + Prettier, pnpm, chia `api/client.ts`, `hooks/`, `stores/`. Gọi API bằng `fetch` (không axios) vì Next cache theo `fetch` | 07 (WEB-01) |
| D-3 ✅ | Types API viết tay (`dtos/` như T-Pro-FE) hay sinh từ OpenAPI (backlog WEB-01)? | **Sinh từ OpenAPI** như backlog: backend IT xuất `openapi.json` vào repo, frontend chạy `openapi-typescript` từ file đó → CI frontend không cần backend chạy; IT báo lỗi nếu file cũ | 07 (WEB-01) |
| D-4 ✅ | Ảnh sản phẩm: URL seed (`cdn.strideshop.dev/seed/…`) không tồn tại | **Ảnh SVG giữ chỗ** do frontend tự sinh theo màu colorway (hình giày/áo chung chung, không thương hiệu) ở `/seed-img/{code}/{n}.svg`; base URL ảnh seed thành cấu hình `strideshop.seed.image-base-url`. Ảnh thật để M5 (upload admin) | WEB-08 |
| D-5 ✅ | Cart API nhận mã SKU (`"sku": "TC3189-42"`, [06 §4.2](../06-api-design.md#42-cart)) hay `skuId`? | **`skuId` (UUID)**: PDP đã trả `skuId` từng size, domain `Cart` dùng `skuId`; đổi 06 §4.2 cho khớp | 06 (CART-01) |
| D-6 ✅ | Giỏ lấy tên, ảnh, giá, size để hiển thị từ đâu? | Module `cart` gọi **use case đọc của `catalog`** (port driving mới, ví dụ `SkuSummaryQueryUseCase`), đúng luật "module khác chỉ vào qua `application`". Giá luôn là giá hiện tại của catalog, không chụp lại; cảnh báo hết hàng/đổi giá ở giỏ là FR-CART-05 (M3) | CART-01 |
| D-7 ✅ | Lưu giỏ guest thế nào? | Schema `cart` (`V4__cart.sql`: `cart`, `cart_line`); giỏ tạo khi thêm món đầu tiên; cookie `cart_id` HttpOnly, `SameSite=Lax`, 30 ngày, gửi qua proxy cùng domain ([07 §5](../07-frontend.md#5-gọi-api)). Dọn giỏ cũ để M5 (job) | CART-01 |

## 3. Tổng quan

| Sprint | Mục tiêu | Story | SP |
|---|---|---|---|
| 7 | Có web chạy được: khung, menu, PLP xem được | WEB-01, WEB-08, WEB-02, WEB-03 | 13 |
| 8 | Lọc ↔ URL, PDP, Home | DISC-01, WEB-04 (desktop), WEB-05, WEB-06 | 15 |
| 9 | Giỏ hàng, phát hành `v0.3.0` | CART-01, CART-02, REL-03 (+ WEB-04 mobile, WEB-07 nếu kịp) | 14 (+5) |

Tổng 42 SP lõi + 5 SP co giãn. So với backlog ban đầu ([13 EPIC-2](../13-roadmap-backlog.md#epic-2-storefront-m2)):

| Thay đổi | Lý do |
|---|---|
| Thêm **WEB-06** Home (2) | Roadmap M2 có Home nhưng backlog chưa có story |
| Thêm **WEB-08** ảnh seed (2) | D-4: không có ảnh thì PLP/PDP không xem được |
| Thêm **REL-03** (1) | Như REL-01, REL-02 |
| **WEB-04** 8 → 5 lõi + 3 co giãn | Tách sheet lọc trên mobile ra phần co giãn |
| **WEB-05** 8 → 6 + **WEB-07** SEO (2, co giãn) | JSON-LD + sitemap tách riêng, có thể dời |
| **CART-01** 5 → 8 | Gồm migration, adapter, 5 endpoint, cookie, gọi sang catalog (D-6); CAT-02 + CAT-04 ở M1 tương đương đã là 10 SP |

Thứ tự phụ thuộc:

```
WEB-01 ─┬─► WEB-08 ─► WEB-03 ─► WEB-04 ─► WEB-06
        └─► WEB-02 ─┘         └─► WEB-05 ─► WEB-07 (co giãn)
DISC-01 ─► CART-01 ─► CART-02 (cần WEB-05: nút Add to Bag) ─► REL-03
```

CART-01 là backend, không phụ thuộc frontend: làm song song được nếu Sprint 8 còn giờ.

---

## 4. Sprint 7 — "Web chạy được"

**Sprint goal**: mở `localhost:3000`, thấy header có menu danh mục thật từ API và một trang PLP có lưới sản phẩm, có ảnh, phân trang được.

**Đọc trước**: [G0.16 Mạng](file:///D:/LearningSE/Lessons/gd0-nen-tang/16-mang-may-tinh.md), [07](../07-frontend.md), [ADR-0004](../adr/0004-nextjs-rendering.md), tài liệu Next.js App Router (Server/Client Components, caching).

### WEB-01 — Khởi tạo frontend (3 SP) ✅

- Chốt D-1, D-2, D-3; cập nhật stack ở [07](../07-frontend.md) và [docs/README](../README.md).
- `frontend/`: Next.js (App Router, TypeScript strict), Tailwind 4, shadcn/ui, TanStack Query, ESLint + Prettier, Vitest + Testing Library; pnpm; `output: "standalone"` ([10](../10-devops.md)).
- Proxy: `next.config.ts` rewrite `/api/v1/*` → backend (dev); Server Component gọi `API_INTERNAL_URL` ([07 §5](../07-frontend.md#5-gọi-api)). `lib/api/client.ts` bọc `fetch`, đọc `UIApiResponse`/`UIPageResponse` và problem+json.
- Types: backend `OpenApiExportIT` ghi `frontend/openapi.json`; `pnpm gen:api` sinh `lib/api/schema.d.ts`.
- Layout `(shop)`: Header (logo chữ, chỗ cho menu, icon giỏ), Footer; design tokens ([07 §9](../07-frontend.md#9-thiết-kế-giao-diện)).
- `.github/workflows/frontend.yml`: install → lint → typecheck → vitest → build, chỉ chạy khi đổi `frontend/**`. `next build` **không** được gọi backend (trang động hoặc ISR theo yêu cầu, không pre-render lúc build).
- Backend: version `0.3.0-SNAPSHOT`.
- Acceptance: `pnpm dev` hiện layout; CI frontend xanh; đổi một field trong API mà không sinh lại types → typecheck đỏ.

### WEB-08 — Ảnh giữ chỗ cho dữ liệu seed (2 SP) *(mới)* ✅

- Chốt D-4. Route `app/seed-img/[kind]/[colors]/[code]/[n]/route.ts` trả SVG (*làm*: thêm `kind` và họ màu vào path vì route không có cách nào khác biết màu; tham số phải nằm trong path chứ không ở query để URL kết thúc bằng `.svg` và `next/image` tự bỏ qua tối ưu): nền theo màu colorway, hình giày hoặc áo đơn giản, số thứ tự ảnh; cache lâu (`immutable`).
- Backend: `strideshop.seed.image-base-url` (mặc định `http://localhost:3000/seed-img`; *đổi ở M4*: `/seed-img`, không kèm domain, để web chạy cổng nào cũng có ảnh); chạy lại seed. DB đã seed trước đó: `infra/docker/dev-seed-images.sql` đổi URL tại chỗ.
- Không dùng ảnh, logo, tên thương hiệu thật.
- Acceptance: PLP và PDP có ảnh, mỗi colorway một màu khác nhau; `next/image` hiển thị được (cấu hình `remotePatterns`).

### WEB-02 — Mega menu từ cây danh mục (3 SP) ✅

- Server Component lấy `GET /categories/tree` (cache 300 s, khớp `Cache-Control` của API).
- Desktop: hover/focus mở menu Men/Women/Kids › Shoes/Clothing › lá; mobile: menu dạng sheet. Link tới `/{slug}`.
- Bàn phím đi được hết menu, `aria-expanded` đúng ([07 §8](../07-frontend.md#8-truy-cập-nfr-a11y-01)).
- Acceptance: component test mở/đóng menu bằng bàn phím; thêm danh mục trong DB → menu đổi sau tối đa 5 phút.

### WEB-03 — PLP: lưới `ProductCard`, phân trang (5 SP) ✅

- Route `app/(shop)/[category]/page.tsx`, SSR động ([07 §1](../07-frontend.md#1-bản-đồ-trang-và-chiến-lược-render)); slug không có → `notFound()`.
- Tiêu đề kèm tổng số (`totalElements`, OBS-04); lưới responsive; `ProductCard`: ảnh (hover đổi ảnh 2 nếu có), tên, line, `PriceTag` (giá, giá sale, % giảm), "N màu", badge, "Hết hàng".
- `lib/money.ts` format VND một chỗ duy nhất.
- Phân trang `?page=` (đếm từ 1, như API).
- Acceptance: unit `money.ts`; component test `ProductCard` (có/không sale, hết hàng); `/men-shoes?page=2` khác trang 1; ảnh đầu `priority`.
- *Làm*: API PLP thêm `hoverImageUrl` (ảnh thứ 2, `null` nếu không có) để thẻ đổi ảnh khi rê chuột. Next.js 16 bỏ `priority`, ảnh đầu dùng `preload` + `fetchPriority="high"`. Slug sai: phần đọc tham số nằm trong `<Suspense>` (bắt buộc với Cache Components) nên trang đã bắt đầu stream, `notFound()` trả nội dung 404 kèm `noindex` nhưng mã HTTP vẫn 200 — chấp nhận ở M2, ghi để xem lại khi làm SEO (WEB-07).

**Demo cuối sprint**: mở web, rê menu, vào "Men › Shoes › Running", lật trang.

---

## 5. Sprint 8 — "Lọc và xem chi tiết"

**Sprint goal**: lọc/sắp xếp PLP bằng URL chia sẻ được; xem PDP, đổi màu, thấy size nào còn hàng.

### DISC-01 — Khảo sát Cart/Checkout/Account (2 SP) ✅

- Quan sát và ghi OBS, bổ sung FR/BD còn thiếu cho giỏ, checkout, tài khoản ở [01](../01-requirements-discovery.md), [02](../02-srs.md) trước khi làm CART-01.
- Kết quả gồm: chốt D-5, D-6, D-7; những gì cần cho M3–M4 ghi vào backlog, không làm ở M2.
- **Kết quả**:
  - Chốt D-5 (`skuId`), D-6 (`catalog` mở use case đọc SKU), D-7 (schema `cart`, cookie) như đề xuất; [06 §4.2](../06-api-design.md#42-cart) đổi sang `skuId`.
  - Thêm [FR-CART-08](../02-srs.md#53-giỏ-hàng-cart) (sửa số lượng, xóa dòng — trước đây chỉ có "thêm") và [BD-06..08](../02-srs.md#7-quyết-định-nghiệp-vụ) (cộng dồn khi thêm lại, giỏ chỉ tạo khi thêm món đầu, giỏ không lưu giá).
  - Đối chiếu domain `Cart` có sẵn (DOM-08) với kế hoạch, hai chỗ phải sửa ở CART-01: `CartLineLimitExceededException` đang là 400 (`ValidationException`) → đổi sang 409 (`ResourceConflictException`) theo BD-06; `Cart.removeItem` bỏ qua SKU không có → use case trả 404 `CART_ITEM_NOT_FOUND`. Số lượng ngoài 1–5 ở request chặn bằng Bean Validation (400) trước khi vào domain (domain ném `IllegalArgumentException` → sẽ thành 500 nếu lọt vào).
  - Để sau: cảnh báo hết hàng/đổi giá ở giỏ (FR-CART-05, M3), gộp giỏ khi đăng nhập (FR-CART-04, M4), dọn giỏ guest quá 30 ngày (job, M5), mã giảm giá (M6).
  - *Chưa làm*: phần tự quan sát trang Cart/Checkout/Account của website tham khảo và ghi OBS mới ([01 §6](../01-requirements-discovery.md#6-bài-tập-tự-làm-khuyến-nghị)) — là bài tập khảo sát của người làm project, Claude không bịa quan sát.

### WEB-04 — FilterPanel + sort đồng bộ URL (5 SP lõi ✅ + 3 SP co giãn ✅)

- `lib/filters.ts`: parse/serialize `searchParams` ↔ bộ lọc (gender, line, color, sport, size, priceMin/Max, onSale, sort, page); đổi bộ lọc thì về trang 1; giá trị lạ bị bỏ qua thay vì làm vỡ trang.
- Desktop: sidebar áp dụng ngay, "Bộ lọc đang chọn" + "Xóa tất cả"; `SortSelect`.
- **Co giãn (3 SP)** ✅: mobile mở bộ lọc dạng sheet, nút "Xem N sản phẩm" ([07 §4](../07-frontend.md#4-component-quan-trọng-từ-quan-sát-obs)).
  - *Làm*: `MobileFilters` dùng lại `FilterPanel` ở chế độ bản nháp (`value`/`onChange`): bấm chọn chỉ đếm lại (`GET /products?…&pageSize=1`, lấy `totalElements`), "Xem N sản phẩm" mới đổi URL (một mục lịch sử); đóng sheet thì bỏ bản nháp.
- Danh sách giá trị lọc (màu, size, sport) tạm là hằng số khớp dữ liệu seed; đếm theo giá trị (facet) là M6.
- Acceptance: unit `filters.ts` (đi rồi về giữ nguyên, giá trị lạ, nhiều giá trị); back/forward trên trình duyệt ra đúng kết quả (FR-SRCH-04).
- *Làm*: URL dùng chữ thường và nối phẩy (`?color=black,white&size=42&sort=price_asc`), một bộ lọc chỉ có một URL (dạng chuẩn) để trùng mục cache; giá min > max thì đổi chỗ. Sidebar chỉ hiện giá trị hợp với danh mục (size giày ở Shoes, size áo ở Clothing; giới tính của nhánh + unisex). Giá là các khoảng chọn sẵn. Checkbox đổi ngay nhờ `useOptimistic`, URL vẫn là nguồn sự thật. Đã thử trên Edge: lọc màu → size → sắp xếp → Back ×2 → Forward → "Xóa tất cả" ra đúng số kết quả.

### WEB-05 — PDP (6 SP) ✅

- Route `app/(shop)/p/[slug]/[code]/page.tsx`, ISR 600 s; slug sai → chuyển về URL đúng; mã không có/DRAFT → `notFound()`.
- `Gallery` (phím mũi tên), `ColorSwatches` (đổi URL, không tải lại cả trang, OBS-15), `SizeSelector` (size hết hàng gạch + `aria-disabled`, OBS-18), giá, badge, mô tả.
- Khối size/tồn kho lấy lại ở client (TanStack Query, không cache) vì trang là ISR.
- `generateMetadata`: title, description, canonical, Open Graph.
- Nút "Thêm vào giỏ" bắt buộc chọn size (FR-CART-02); nối API ở CART-02.
- Acceptance: component test `SizeSelector` không cho chọn size hết hàng; xem nguồn PDP thấy tên và giá.
- *Làm*: "ISR 600 s" viết bằng `getProduct` `'use cache'` + `cacheLife({ revalidate: 600 })` + tag `product:{code}` (docs/07 §5). Tồn kho tải lại bằng TanStack Query với dữ liệu server làm giá trị ban đầu; size vừa hết hàng thì bỏ chọn, mọi size hết thì nút thành "Hết hàng". `SizeSelector` là radiogroup (mũi tên bỏ qua size hết hàng). Đổi màu là `next/link` (push, không tải lại trang). `metadataBase` lấy từ `SITE_URL`. Đã thử trên Edge: slug sai → URL đúng, chưa chọn size → "Vui lòng chọn size", đổi màu không reload, phím mũi tên đổi ảnh. Mã không có: nội dung 404 + `noindex`, mã HTTP 200 (như PLP, xem WEB-03).

### WEB-06 — Home (2 SP) *(mới)* ✅

- ISR 300 s: banner tĩnh, lối vào Men/Women/Kids, dải "Hàng mới" (8 thẻ từ `GET /products?sort=newest&pageSize=8`).
- Không có API "collection" (OBS-03) và announcement bar cấu hình được (OBS-01) — để M5/M6.
- *Làm*: banner và lối vào là tĩnh (prerender lúc build); dải "Hàng mới" lấy khi có request (`connection()`) và cache 300 s, API lỗi thì hiện thông báo thay vì vỡ trang.

### WEB-07 — JSON-LD + sitemap (2 SP, co giãn) *(tách từ WEB-05)* ✅

- JSON-LD `Product` + `Offer` + `BreadcrumbList` trên PDP; `sitemap.ts`, `robots.ts` ([07 §6](../07-frontend.md#6-seo-nfr-seo-01)).
- *Làm*: `lib/seo.ts` (hàm thuần, có test) + `<JsonLd>`; PLP có `BreadcrumbList`. Chưa có `AggregateRating` vì PDP chưa có đánh giá thật (review ở mốc sau). `sitemap.xml` lấy khi có request (build không cần backend): trang chủ, 33 danh mục, 4.316 colorway (45 lần gọi `/products` cỡ 96, cache 1 ngày). `robots.txt` chặn `/cart`, `/api/`. `notFound()` trong Suspense vẫn trả HTTP 200 → TD-09.

**Demo cuối sprint**: lọc "Men › Shoes, size 42, màu đen, giá tăng dần", gửi link cho người khác mở ra đúng kết quả; vào PDP đổi màu.

---

## 6. Sprint 9 — "Giỏ hàng"

**Sprint goal**: guest thêm sản phẩm vào giỏ từ PDP, thấy số trên mini-cart, sửa và xóa trong trang Cart; phát hành `v0.3.0`.

### CART-01 — Cart API cho guest (8 SP) ✅

- Chốt D-5, D-6, D-7; sửa [06 §4.2](../06-api-design.md#42-cart) (`skuId`), [05](../05-database-design.md) (schema `cart`).
- `V4__cart.sql`; module `cart` theo khuôn A1A ([14](../14-backend-structure-conventions.md), [15](../15-backend-code-templates.md)): JPA entity, `CartPersistenceAdapter` (trả TD-06 cho `Cart`), use case thêm/sửa/xóa/xem/đếm.
- Endpoint: `GET /cart`, `POST /cart/items`, `PATCH /cart/items/{skuId}`, `DELETE /cart/items/{skuId}`, `GET /cart/count`; response bọc `UIApiResponse`. Mã giảm giá (`/cart/promo-code`) để M6.
- Cookie `cart_id` đặt ở lần thêm đầu tiên; cookie sai/hết hạn → coi như giỏ rỗng.
- `catalog` mở `SkuSummaryQueryUseCase` (tên, ảnh, giá hiện tại, size, mã colorway theo `skuId`); SKU không tồn tại hoặc sản phẩm chưa publish → 404 `SKU_NOT_FOUND`.
- Không giữ hàng khi ở giỏ (BD-01); vượt 5 đơn vị → 409 `CART_LINE_LIMIT_EXCEEDED`; xóa dòng không có → 404 `CART_ITEM_NOT_FOUND`.
- Acceptance: IT luồng cookie (lần đầu nhận cookie, lần sau dùng lại); bảng test giới hạn 1–5; ArchUnit: `cart` không import `catalog.domain`.
- *Làm*: theo kết quả DISC-01 — `CartLineLimitExceededException` thành 409, xóa dòng không có → 404, số lượng ngoài 1–5 chặn bằng Bean Validation (400). `catalog` mở `SkuSummaryQueryUseCase` (adapter JDBC một câu SQL). `cart_line` là `@ElementCollection` + `@OrderColumn`, UNIQUE theo SKU để deferred (xem [05](../05-database-design.md#schema-cart-cart-01-v4__cartsql-cart-05-v17__one_cart_per_customersql)). Body không trả id giỏ (chỉ nằm trong cookie HttpOnly). Lỗi optimistic lock khi hai tab cùng sửa giỏ vẫn ra 500 → TD-08.

### CART-02 — Add to Bag + mini-cart + trang Cart (5 SP) ✅

- PDP: "Thêm vào giỏ" gọi `POST /cart/items`, **optimistic** tăng mini-cart ngay, lỗi thì hoàn lại + toast ([07 §3](../07-frontend.md#3-quản-lý-state)).
- `MiniCart` (client component trong header) đọc `GET /cart/count`.
- `/cart` (CSR): danh sách dòng (ảnh, tên, màu, size, giá), đổi số lượng 1–5, xóa, tạm tính.
- Acceptance: component test hoàn lại khi API lỗi; luồng tay: thêm từ PDP → mini-cart → Cart → sửa → xóa.
- *Làm*: `hooks/useCart.ts` — hai mục cache `['cart']` và `['cart','count']`; thêm vào giỏ optimistic (huỷ lần tải số đang chạy, cộng ngay, lỗi thì trả về số cũ + toast theo `code`), thành công thì lấy giỏ server trả về làm sự thật. Đổi số lượng/xóa ở `/cart` chờ server (không optimistic), lỗi thì tải lại giỏ. Toast bằng `sonner` (shadcn). Trang `/cart` `noindex`. Thử tay trên Edge: cookie `cart_id` HttpOnly đi qua rewrite, giữ sau reload.

### WEB-09 — Tái cấu trúc frontend (ngoài kế hoạch) ✅

- Theo yêu cầu của chủ dự án sau khi xem cấu trúc frontend M2: [ADR-0009](../adr/0009-frontend-structure.md). Feature trùng module backend (`catalog`, `search`, `cart`, `devseed`), mỗi feature cùng khuôn `api/ components/ hooks/ lib/ __tests__/ index.ts server.ts`, `app/` chỉ routing, ESLint chặn import sai chiều.
- URL đổi: `/{slug}` → `/categories/{slug}`, `/p/{slug}/{code}` → `/products/{slug}/{code}` (chưa có người dùng thật, không redirect); đường dẫn dựng qua `shared/lib/routes.ts`.
- Bỏ viết cứng: câu chữ vào `shared/i18n`, cấu hình lọc vào `search/lib/search-config.ts`, giới hạn số lượng giỏ lấy từ API (`maxQuantityPerLine` thêm vào `CartResponse`). Tên lối vào Home lấy từ cây danh mục.
- Đường dẫn file trong các ghi chú *Làm* ở trên là của bản trước WEB-09; bản hiện tại xem [07 §2](../07-frontend.md#2-cấu-trúc-thư-mục).

### REL-03 — Phát hành `v0.3.0` (1 SP) ✅

- Ma trận truy vết, CHANGELOG, `docs/perf/web-vitals.md`, tag + GitHub Release, retro M2 (§8), cập nhật [13](../13-roadmap-backlog.md).

**Demo cuối sprint**: luồng đầy đủ ở exit criteria trên máy local.

---

## 7. Rủi ro và điều chỉnh phạm vi

| Rủi ro | Xử lý |
|---|---|
| 42 SP lõi > 3 × 13 | **Đường cắt**: WEB-04 mobile sheet và WEB-07 SEO làm cuối, trễ thì dời sang đầu M3. Tag `v0.3.0` không chờ hai phần này |
| Frontend là phần mới, ước lượng kém chắc | Đo giờ thật từng story ở Sprint 7; nếu vượt > 30% thì cắt sớm ở Sprint 8, không đợi cuối mốc |
| Next.js/shadcn/Tailwind đổi bản lớn | Chốt bản ở WEB-01 (D-1), ghi lại; không nâng cấp giữa mốc |
| `next build` cần backend chạy (pre-render) làm CI đỏ | Trang dùng dữ liệu đều động hoặc ISR theo yêu cầu; CI frontend chỉ cần `openapi.json` |
| Cookie `cart_id` mất khi đi qua proxy | Client luôn gọi cùng domain qua rewrite; test cookie ở IT backend và thử tay trên trình duyệt ở CART-02 |
| Types frontend lệch API | D-3: types sinh từ `openapi.json`; IT backend báo khi file cũ |
| AI viết hộ phần cốt lõi ([13 §6](../13-roadmap-backlog.md#6-dùng-ai-coding-tools-có-kiểm-soát)) | Tự viết: `filters.ts` (URL ↔ bộ lọc) và optimistic Add to Bag. AI dùng cho khung trang, component giao diện, test boilerplate |
| Lệch khuôn có sẵn (bài học M1) | Trước mỗi story frontend, đối chiếu T-Pro-FE (D-2); backend `cart` đối chiếu A1A như M1 |

## 8. Retro M2

> **Bản nháp** — Claude soạn từ số liệu; phần cảm nhận cần chủ dự án tự viết lại.

### 8.1. Số liệu

| | Kế hoạch | Thực tế |
|---|---|---|
| Story | 12 (42 SP lõi + 5 co giãn) | 12 xong, cả 2 phần co giãn (WEB-04 mobile, WEB-07); thêm WEB-09 tái cấu trúc frontend (ngoài kế hoạch) |
| Test backend | giữ ngưỡng M1 | 459 unit + 101 IT, JaCoCo ≥ 80%, PIT 96% |
| Test frontend | `filters`, `money`, `SizeSelector`, `ProductCard` | 55 test Vitest (thêm optimistic giỏ, sheet lọc mobile, JSON-LD) |
| Lighthouse mobile (PLP/PDP) | ghi mốc | Performance 85–89, A11y 100, SEO 92, LCP 3,8–4,2 s, CLS 0 ([web-vitals](../perf/web-vitals.md)) |

### 8.2. Làm tốt

- URL là nguồn sự thật của bộ lọc: một hàm `parseFilters`/`serializeFilters` thuần, test đi-rồi-về; back/forward và chia sẻ link đúng mà không cần state riêng.
- Types frontend sinh từ OpenAPI do IT backend xuất: đổi API mà quên frontend thì CI đỏ ngay.
- Cache Components: `connection()` trong Suspense nên `next build` không cần backend, CI frontend chạy độc lập.
- Thử tay bằng trình duyệt headless (Playwright + Edge) bắt được chỗ test component không thấy: cookie `cart_id` qua rewrite, back/forward cần chờ điều hướng xong.

### 8.3. Cần cải thiện

- LCP 3,8–4,2 s chưa đạt NFR-PERF-03 (< 2,5 s); `notFound()` trả HTTP 200 (TD-09); SEO 92 vì metadata stream vào `<body>` — gom lại xử lý cùng gate M5.
- DISC-01: phần quan sát site thật (OBS) cần chủ dự án tự làm; ở M2 mới chốt quyết định API/quy tắc giỏ.
- PR xếp chồng nhiều tầng (WEB-06 → CART-01 → CART-02 → WEB-04 mobile → WEB-07 → REL-03): `git rebase --update-refs` sau mỗi lần merge giúp đẩy cả chồng một lệnh.
- Cấu trúc frontend ban đầu chia theo loại file, nhiều chỗ viết cứng; phải làm lại cuối mốc (WEB-09, ADR-0009). Bài học: chốt cấu trúc và luật import ngay ở story khởi tạo (WEB-01), như ArchUnit bên backend.
- *(Chủ dự án bổ sung: phần tự viết / AI viết ở `filters.ts` và `use-cart.ts` so với cam kết §7.)*

### 8.4. Mang sang M3

- Optimistic lock giỏ (TD-08) → 409 cùng lúc với xung đột ở checkout.
- FR-CART-05 (kiểm tồn kho, đổi giá khi xem giỏ) và `OUT_OF_STOCK` ở toast Add to Bag.
- Trang `/cart` đã có chỗ cho nút "Thanh toán" và phí vận chuyển.
