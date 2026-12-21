# 07 — Frontend (Next.js)

| | |
|---|---|
| **Đọc trước** | [G0.16 Mạng: HTTP, HTTPS, "gõ URL thì chuyện gì xảy ra"](file:///D:/LearningSE/Lessons/gd0-nen-tang/16-mang-may-tinh.md), [ADR-0004](adr/0004-nextjs-rendering.md) |
| **Stack** | Next.js 16.5 App Router (Cache Components), React 19, TypeScript strict, Tailwind CSS 4, shadcn/ui (Radix, preset Nova), TanStack Query 5, React Hook Form + Zod, Stripe Elements; Vitest + Testing Library, ESLint + Prettier, pnpm |
| **Chốt ở WEB-01** | D-1: bản ổn định mới nhất lúc làm (Next.js 16.5.1, React 19.3, Tailwind 4.3), không nâng bản lớn giữa M2. D-2: Next.js + shadcn/ui cho shop; kèm TanStack Query, Zustand, React Hook Form, Tailwind 4, Vitest, ESLint + Prettier (cùng `.prettierrc`), pnpm; gọi API bằng `fetch` (không axios). D-3: types sinh từ `openapi.json` ([§5](#5-gọi-api)) |

## 1. Bản đồ trang và chiến lược render

Nguyên tắc: **trang càng công khai, càng cần SEO và càng ít thay đổi theo người dùng → càng render sớm (build/cache)**. Phần cá nhân hóa (giỏ, tồn kho của từng size) tách thành client component nhỏ.

| Route | Trang | Render | Lý do |
|---|---|---|---|
| `/` | Home | **ISR** (revalidate 300s) | Nội dung campaign đổi theo giờ, cần nhanh |
| `/categories/[slug]` ví dụ `/categories/men-shoes` | PLP | **SSR động** (dùng `searchParams`) + cache fetch 60s | Tổ hợp filter vô hạn, vẫn cần SEO cho trang không filter |
| `/products/[slug]/[code]` | PDP | **ISR** (revalidate 600s) + on-demand revalidate khi admin sửa; khối tồn kho/size là **client** fetch | Phần lớn tĩnh; tồn kho thay đổi liên tục |
| `/search?q=` | Kết quả tìm (WEB-17) | SSR, `noindex` | Dùng chung khung PLP, giữ từ khóa khi đổi bộ lọc, sắp xếp và phân trang. Từ khóa trống hiển thị toàn cửa hàng |
| `/cart` | Giỏ | **CSR** | Riêng tư, không SEO |
| `/wishlist` | Yêu thích (WISH-01) | CSR, `noindex` | Dùng chung cho khách và thành viên. Mã ngừng bán chỉ hiện mã và nút bỏ, không có liên kết mua |
| `/checkout/*` | Thanh toán | CSR, `noindex` | Riêng tư, Stripe Elements |
| `/login`, `/register` | Đăng nhập, đăng ký | CSR, `noindex` | Riêng tư |
| `/forgot-password`, `/reset-password` | Quên mật khẩu, đặt mật khẩu mới từ link email (AUTH-03) | CSR, `noindex`; `/reset-password` thêm `Referrer-Policy: no-referrer` | Riêng tư |
| `/account/*` | Tài khoản | CSR, chặn bằng `src/proxy.ts` (middleware của Next 16) và `AccountGate` | Riêng tư |
| `/orders/lookup` (ORD-13) | Khách vãng lai tra đơn bằng mã + email; `?number=` từ link email điền sẵn mã | CSR, `noindex` | Riêng tư |
| `/admin` | Tổng quan quản trị: đơn đang chờ, đơn mới nhất; admin thấy thêm số sản phẩm | CSR, `noindex`, như dòng dưới | Nội bộ |
| `/admin/orders`, `/admin/orders/[orderNumber]` | Staff xử lý đơn (WEB-16) | CSR, `noindex`, chặn bằng `src/proxy.ts` và `StaffGate` | Nội bộ |
| `/admin/products`, `/admin/products/new`, `/admin/products/[productId]` | Admin quản lý sản phẩm (WEB-15) | CSR, `noindex`, như trên và thêm `AdminGate` | Nội bộ |

## 2. Cấu trúc thư mục

Theo [ADR-0009](adr/0009-frontend-structure.md): feature trùng tên module backend, mỗi feature cùng một khuôn, `app/` chỉ là routing.

```
frontend/
├── src/
│   ├── app/
│   │   ├── layout.tsx, providers.tsx, globals.css
│   │   ├── (shop)/
│   │   │   ├── layout.tsx                       Header (menu, ô tìm kiếm, tài khoản, mini-cart), Footer
│   │   │   ├── page.tsx                         Home
│   │   │   ├── categories/[slug]/page.tsx       PLP
│   │   │   ├── search/page.tsx                  Kết quả tìm kiếm
│   │   │   ├── products/[slug]/[code]/page.tsx  PDP
│   │   │   ├── cart/page.tsx
│   │   │   └── account/                         layout (AccountGate), orders/, orders/[orderNumber]/
│   │   ├── admin/                               khung riêng (StaffGate), orders/, orders/[orderNumber]/ (WEB-16), products/ (WEB-15)
│   │   ├── seed-img/…/route.ts                  ảnh giữ chỗ cho dữ liệu seed (devseed)
│   │   ├── media/products/[file]/route.ts       ảnh sản phẩm từ kho ảnh (ADM-02)
│   │   └── sitemap.ts, robots.ts
│   ├── proxy.ts                                 chặn `/account/*`, `/admin/*` khi không có cookie `signed_in` (WEB-13, WEB-16)
│   ├── features/
│   │   ├── catalog/   danh mục (menu, banner, lối vào), PDP (gallery, màu, size, JSON-LD Product)
│   │   ├── search/    PLP: bộ lọc ↔ URL, sắp xếp, phân trang, thẻ sản phẩm, "Hàng mới"
│   │   ├── cart/      giỏ: hook optimistic, mini-cart, trang giỏ, cảnh báo dòng thiếu/hết hàng theo `stock` (CART-03)
│   │   ├── identity/  đăng ký, đăng nhập, menu tài khoản, xóa dữ liệu đã tải khi đổi người dùng
│   │   ├── customer/  sổ địa chỉ `/account/addresses`, ô "Địa chỉ đã lưu" ở checkout (CUS-01)
│   │   ├── ordering/  checkout `/checkout` (3 bước, React Hook Form + Zod), đặt đơn idempotent, nhập thẻ (Stripe Elements), xác nhận
│   │   └── devseed/   SVG giữ chỗ
│   │       (mỗi feature: api/<module>.server.ts · api/<module>.client.ts · components/ · hooks/ · lib/ · __tests__/ · index.ts · server.ts)
│   └── shared/
│       ├── ui/          shadcn
│       ├── components/  breadcrumb (+ JSON-LD BreadcrumbList), json-ld, price-tag
│       ├── lib/         api-client, http, session, address-fields (ô địa chỉ dùng chung checkout + sổ địa chỉ), email-field, api-types (+ api-schema.d.ts sinh từ OpenAPI), money, routes, site, structured-data, utils
│       └── i18n/        vi.ts
└── tests/               setup Vitest, renderWithQueryClient (E2E nằm ở e2e/ gốc repo, docs/09 §5)
```

Luật (ESLint `no-restricted-imports`, chạy trong `pnpm lint`):
- `app → features → shared`; `shared` không import `features`/`app`.
- Feature dùng feature khác chỉ qua `index.ts` (dùng được ở client) hoặc `server.ts` (fetch có `'use cache'`, Server Component, metadata). Riêng `app` dùng thêm `admin.ts`: màn hình quản trị, tách khỏi `index.ts` để trang của khách không phải tải theo (WEB-15).
- Tên file kebab-case; hậu tố chỉ `.server.ts`, `.client.ts`, `.test.ts(x)`.
- URL dựng qua `shared/lib/routes.ts`; câu chữ ở `shared/i18n`; cấu hình lọc ở `search/lib/search-config.ts`.

## 3. Quản lý state

| Loại state | Công cụ | Ví dụ |
|---|---|---|
| Server state | **TanStack Query** (client) / `fetch` trong RSC (server) | Giỏ hàng, đơn hàng, tồn kho ở trang quản trị |
| URL state | `searchParams` | Filter, sort, page, màu đang chọn trên PDP |
| UI state dùng chung | React context, `useSyncExternalStore` | Bộ lọc đang chờ áp dụng, phiên đăng nhập. D-2 có tính Zustand nhưng chưa chỗ nào cần |
| Form state | React Hook Form + Zod | Địa chỉ, đăng ký |

Thêm vào giỏ dùng **optimistic update**: tăng số ở mini-cart ngay, rollback + toast nếu API từ chối (`CART_LINE_LIMIT_EXCEEDED`, `SKU_NOT_FOUND`, lỗi mạng; `OUT_OF_STOCK` khi M3 kiểm tồn ở giỏ). Cài đặt ở `features/cart/hooks/use-cart.ts` (CART-02): cache `['cart','count']` cho mini-cart, `['cart']` cho trang `/cart`; mọi mutation trả giỏ mới nhất và ghi đè cả hai. Đổi số lượng/xóa ở trang giỏ không optimistic (chờ server, khóa ô chọn trong lúc chờ). Toast dùng `sonner`.

**Gộp giỏ khi đăng nhập** (CART-05): `signIn(credentials, mergeGuestShopping)` gọi `POST /cart/merge` khi đã có token nhưng **chưa** báo cho trang là đã đăng nhập, nên lần tải giỏ đầu tiên của tài khoản luôn thấy giỏ đã gộp (đăng nhập từ `/checkout` không gặp giỏ trống). `shared` không import feature nên việc gộp đưa vào bằng callback. Bước này đang giữ khóa phiên nên phải dùng `request` kèm token; `apiFetch` sẽ chờ chính khóa đó. Mất mạng hoặc 5xx thì gửi lại một lần; vẫn hỏng thì báo toast và vẫn cho đăng nhập.

**Yêu thích** (WISH-01) dùng `WishlistProvider` cho header, thẻ sản phẩm và PDP. Khách lưu mã phối màu trong `localStorage` ở khóa `strideshop.wishlist`. Khi đăng ký hoặc đăng nhập, `mergeGuestShopping` gộp giỏ và danh sách song song, chỉ xóa các lô đã gộp thành công. Mỗi lô tối đa 100 mã. Thành viên dùng cache `["wishlist", accountId]`, cập nhật nút tim ngay, gửi PUT và DELETE theo thứ tự bấm rồi đọc lại danh sách. Chỉ trang `/wishlist` gọi `/products/cards` để lấy thông tin thẻ theo lô.

**Checkout** (WEB-10, M3 plan D-11): `features/ordering`. Một form React Hook Form + Zod cho cả 2 bước (REV-07: giao hàng tiêu chuẩn là cách giao duy nhất nên không đứng thành bước riêng), bước ở `?step=` (mở thẳng bước chưa tới thì về bước đầu chưa xong). Bản nháp nằm ở `sessionStorage` của tab (`lib/checkout-draft.ts`): tải lại trang không mất gì; xóa khi việc mua xong (COD đặt xong, thẻ trả xong) và khi đăng xuất ở bất kỳ tab nào (`shared/lib/session.ts`). Khách vãng lai thấy lời mời đăng nhập để được miễn phí giao hàng. Luật Zod chép đúng luật backend (số điện thoại Việt Nam 10–11 số sau khi bỏ dấu cách/`+84`, 100 ký tự) để báo lỗi tiếng Việt ngay. Tiền chỉ lấy từ `/checkout/quote`. `Idempotency-Key` **gắn với body** (`lib/idempotency-key.ts`, `sessionStorage`): cùng body → cùng key (bấm lại sau lỗi mạng, 5xx, `REQUEST_IN_PROGRESS` không đặt trùng), body khác → key mới (không gặp 422), có kết quả cuối (2xx hoặc 4xx server đã lưu) → bỏ key. Lỗi về giỏ (`INSUFFICIENT_STOCK`, `CART_EMPTY`, `CART_ITEM_UNAVAILABLE`) đưa về `/cart`; giỏ tải lại, và từ CART-03 tự đánh dấu dòng thiếu theo `stock` của server (trước đó checkout ghi dòng thiếu vào `sessionStorage`), khóa nút "Thanh toán" tới khi số lượng vừa với kho. Body đặt đơn mang `expectedTotal` và `expectedCartVersion` của báo giá **đang hiện** ở tóm tắt (BD-12, REV-07): body đổi theo giỏ nên key cũng đổi theo, không cần cơ chế riêng phía web; nút "Đặt hàng" khóa lúc báo giá đang tải lại để khách không đồng ý một con số sắp đổi. `PRICE_CHANGED` hoặc `CART_CHANGED` → ở lại bước thanh toán, form giữ nguyên, tải lại báo giá, câu báo nằm ngay dưới nút (`role="alert"`, không chỉ toast). Báo giá và giỏ dùng `staleTime: 0`; tab khác sửa giỏ thì `CartSync` (`BroadcastChannel`) đọc lại ngay. Đặt xong mà bấm Back: giỏ đã trống, trang chỉ tới đơn vừa đặt.

**Nhập thẻ và xác nhận** (WEB-11): đơn thẻ đặt xong (`PENDING_PAYMENT`) sang `/checkout/payment/[orderNumber]` — trang riêng theo mã đơn chứ không phải bước thứ 4 trong state của form, vì đơn đã nằm trên server: tải lại trang hay quay lại từ trang xác nhận vẫn trả tiếp được (đơn của tài khoản: đang đăng nhập; đơn guest: cookie `order_access`, 1 giờ). Trang gọi `POST /checkout/orders/{n}/payment` (query, gọi lại an toàn, không tự gọi lại khi đổi tab) lấy `clientSecret` cho Payment Element (`@stripe/react-stripe-js`, locale `vi`); 503 → nút "Thử lại"; `ORDER_NOT_PAYABLE`/`PAYMENT_CLOSED` hoặc đơn đã hết chờ → sang trang xác nhận. `stripe.confirmPayment` với `redirect: 'if_required'`: thẻ không cần 3-D Secure xong ngay tại trang, thẻ cần thì Stripe về `return_url` = trang xác nhận. Thẻ bị từ chối → ở lại, hiện câu của Stripe, thử tiếp trên cùng PaymentIntent (BD-14). Trang xác nhận **không** tin client: đơn còn `PENDING_PAYMENT` thì hỏi lại mỗi 2 giây trong 30 giây chờ webhook; `PAID` → làm mới giỏ (server đã trừ hàng khỏi giỏ); hết giờ → mời tải lại hoặc quay lại nhập thẻ; `EXPIRED`/`CANCELLED` → hàng đã nhả, tiền lỡ trừ được hoàn tự động (BD-11). Publishable key `STRIPE_PUBLISHABLE_KEY` (`frontend/.env.example`), trang thanh toán đọc ở server lúc chạy rồi truyền xuống component (M5 plan D-2: một image cho mọi môi trường, trước M5 là `NEXT_PUBLIC_…` ghi lúc build); thiếu key hoặc backend dùng cổng giả `FAKE` → thẻ báo "chưa cấu hình", COD vẫn chạy.

**Quên mật khẩu** (AUTH-03): form đăng nhập có link "Quên mật khẩu?" sang `/forgot-password`. Gửi email xong luôn hiện cùng một câu "nếu email có tài khoản…" (API cũng không nói). Link trong email là `/reset-password#token=…`: `ResetPasswordForm` đọc token sau `#` một lần rồi xóa khỏi thanh địa chỉ (`history.replaceState`). Đổi xong thì **tải lại** trang `/login?reset=1` (không chỉ chuyển trang): nếu tab này đang đăng nhập thì phiên đó vừa bị hủy, phải quên access token trong bộ nhớ; form đăng nhập thấy `reset=1` thì báo đã đổi mật khẩu. Link hỏng (`RESET_TOKEN_INVALID`) hay thiếu token thì thay form bằng nút "Xin link mới"; `PASSWORD_TOO_COMMON` hiện dưới ô mật khẩu. `request()` trả `undefined` cho mọi response 2xx không có body (202 của `/password/forgot`).

**Tài khoản** (WEB-13): `/account/orders` (lịch sử, `?page=`) và `/account/orders/[orderNumber]` gọi `GET /orders`, `GET /orders/{n}`, luôn tải lại khi mở trang (`staleTime: 0`): đơn đổi trạng thái ở nơi khác. Chặn hai lớp: `proxy.ts` xem cookie `signed_in` trước khi tải trang; `AccountGate` thấy phiên là `guest` (cookie còn mà phiên đã hết, hoặc hết phiên lúc đang xem) thì ẩn trang và về `/login?next=`. Lúc chưa biết là ai vẫn vẽ trang, vì request tự chờ phiên. Checkout điền sẵn email tài khoản, trừ khi khách đã tự gõ email khác.

**Staff xử lý đơn** (WEB-16): `/admin/orders?status=&from=&to=&page=` và `/admin/orders/[orderNumber]`, trong cùng app Next (M5 plan Q-4).
- **Chặn ba lớp**: `proxy.ts` đưa người chưa đăng nhập sang `/login`; `StaffGate` báo không có quyền cho tài khoản khách; API trả 403. Chỉ lớp API là bảo vệ thật. Server Next không chặn theo vai trò được vì không thấy access token (chỉ nằm trong bộ nhớ trình duyệt).
- **Bộ lọc nằm trên URL** (`staff-filter.ts`), giá trị lạ thì coi như không lọc.
- **Nút vẽ theo `nextSteps` của API**, không chép bảng chuyển trạng thái sang web. Sau mỗi lần bấm, đúng hay lỗi, đều tải lại đơn rồi mới mở khóa nút; 409 thì nói đơn đang ở trạng thái nào. Mỗi lần chuyển gửi kèm `from`, trạng thái lúc nhân viên bấm nút hoặc mở hộp thoại, để server từ chối màn hình đã cũ.
- Danh sách không hiện email khách; email, điện thoại chỉ ở trang chi tiết ([08](08-security.md)).

**Admin quản lý sản phẩm** (WEB-15): `/admin/products?q=&status=&page=`, `/admin/products/new`, `/admin/products/[productId]`; code ở `features/catalog/components/admin`. Chỉ `ADMIN`: `STAFF` không thấy link, gõ thẳng URL thì `AdminGate` báo không có quyền, API trả 403.
- **Mỗi phần tự lưu** (thông tin chung, từng màu, ảnh, size, kho, đưa ra bán), mỗi lúc một thao tác.
- **Không đè lên người khác** (`use-product-editor.ts`): trang giữ một bản sản phẩm đang nhìn, mọi ô và `version` gửi đi đều từ bản đó. Bản này chỉ đổi khi chính admin lưu xong hoặc bấm "Tải lại bản mới". Trang vẫn tải lại ngầm nhưng chỉ để phát hiện có bản mới hơn. Gặp 409 hoặc thấy bản mới thì khóa các nút lưu, hỏi `GET /admin/products/{id}/last-edit` và nói ai sửa, lúc nào; chữ đang gõ vẫn còn để chép ra.
- **Ảnh**: trình duyệt tải thẳng lên kho ảnh, không gửi kèm access token, rồi mới gắn vào màu. Kéo thả để đổi thứ tự; bàn phím và điện thoại dùng nút mũi tên.
- **Chỉnh kho**: bấm lại cùng nội dung sau khi mất mạng thì dùng lại `Idempotency-Key` cũ nên không cộng hai lần. Đổi nội dung hoặc mở lại hộp thoại là lần chỉnh mới.
- **Cửa hàng đổi ngay** (M5 plan D-9): lưu xong trang gọi `POST /admin/products/{id}/refresh-shop` của Next (không phải backend). Route này dùng token của admin để đọc sản phẩm từ backend, nên chỉ `ADMIN` xóa được cache, rồi `revalidateTag` từng `product:<mã màu>` và `product-lists` (PLP, "Hàng mới"). Không gọi được thì trang báo khách có thể thấy bản cũ tối đa 10 phút.
- Chưa có màn hình danh mục (TD-29).

**Hủy đơn** (WEB-14): trang chi tiết đơn có nút "Hủy đơn hàng" khi đơn còn `PENDING_PAYMENT`, `PAID`, `CONFIRMED_COD`; bấm thì hỏi lại bằng `AlertDialog` (`shared/ui/alert-dialog.tsx`, bấm ra ngoài không đóng). Gọi `POST /orders/{n}/cancel`, xong thì ghi đơn trả về vào cache. 409 thì tải lại đơn rồi nói theo trạng thái mới: tab khác đã hủy → báo đã hủy; nhân viên đã xử lý → "đơn vừa chuyển sang …"; còn hủy được → mời thử lại. 503 `PAYMENT_NOT_SETTLED` → mời thử lại sau. Khung thông tin đơn có dòng "Hoàn tiền" (`Đang hoàn tiền`, `Đã hoàn tiền`) khi `refundStatus` khác `NONE`. Nút chỉ là gợi ý: server vẫn quyết định đơn có hủy được không.

**Trang cũ vẫn còn trong DOM**: với Cache Components, Next.js chỉ ẩn vài trang vừa rời đi, mọi ô nhập còn nguyên chữ. Form có dữ liệu nhạy cảm phải tự xóa khi bị ẩn (`AuthForm` xóa mật khẩu trong cleanup của `useEffect`); id của ô phải có tiền tố theo form (`TextField` có prop `form`).

## 4. Component quan trọng (từ quan sát OBS)

| Component | Hành vi | OBS |
|---|---|---|
| `ProductCard` | Ảnh (hover đổi ảnh thứ 2), giá/giá sale/% giảm, "N colors", badge, rating. Nút yêu thích theo phối màu (`aria-pressed`, WISH-01) | 09–13 |
| `FilterPanel` | Desktop áp dụng ngay. Sheet trên điện thoại đếm theo bản nháp, chỉ đổi URL khi bấm “Xem N sản phẩm”. Cả hai hiện số đếm cho giới tính, dòng sản phẩm, môn thể thao, màu và size | 05–07 |
| `SizeSelector` | Lưới size; size hết hàng bị gạch, không chọn được; "Sắp hết hàng" ⏳ M6 (FR-CAT-06); bắt buộc chọn trước khi Add to Bag | 18 |
| `ColorSwatches` | Đổi colorway → đổi URL (`/products/slug/CODE`), không reload toàn trang | 15 |
| `PriceTag` | Một nguồn format tiền duy nhất | 09 |
| `MiniCart` | Client component riêng trong header, cập nhật sau mutation | 02, 25 |
| `SearchBox` | Ô tìm kiếm ở header (SRCH-03), combobox theo WAI-ARIA APG: gợi ý từ 2 ký tự, chờ ngừng gõ 250 ms, request cũ bị hủy (`signal`), ↑/↓ chọn, Enter mở sản phẩm, chưa chọn thì Enter tới `/search?q=` (WEB-17), Esc đóng rồi xóa. Mobile: hàng thứ hai của header | — |

## 5. Gọi API

Với trang danh mục và tìm kiếm (WEB-17), server gọi `/products` và [`/products/facets`](06-api-design.md#21-số-đếm-bộ-lọc--get-apiv1productsfacets) song song. `Suspense` tách phần đếm khỏi lưới sản phẩm. Trong lúc chờ hoặc khi đếm lỗi, bộ lọc vẫn dùng được và không hiện số. Khi có kết quả đếm, giá trị vắng trong nhóm được tính là 0. Lựa chọn đó hiện mờ nhưng vẫn bấm được vì chỉ mục có thể cập nhật chậm hơn tồn kho. Nếu danh sách trống, trang gợi ý quay về trang đầu, bỏ bộ lọc hoặc thử từ khóa khác tùy nguyên nhân.

- **Server Components** gọi backend trực tiếp qua mạng nội bộ (`API_INTERNAL_URL`), có `next: { revalidate, tags }`.
- **Client** gọi qua cùng domain `/api/v1/*` (reverse proxy) để cookie HttpOnly hoạt động và tránh CORS.
- Access token giữ **trong bộ nhớ** (không localStorage); hết hạn → gọi `/auth/refresh` (cookie) tự động một lần rồi retry. *WEB-12*: luật ở `shared/lib/session.ts`, `apiFetch` tự dùng, feature không phải biết gì về token. Request đầu tiên sau khi tải lại trang chờ xin xong token rồi mới gửi. `useSession()` (`features/identity`) cho component biết ai đang đăng nhập: `unknown` (trang vừa mở), `guest`, `signed-in`.
- Types sinh từ OpenAPI (D-3): backend `OpenApiExportIT` ghi `frontend/openapi.json` (file commit vào repo; IT đỏ nếu file cũ). `pnpm install` tự chạy `pnpm gen:api` → `src/shared/lib/api-schema.d.ts` (không commit). Trường record Java mặc định là bắt buộc; trường có thể `null` thì backend đánh dấu `@Schema(nullable = true)`. Tên ngắn ở `lib/types.ts` của từng feature (phần chung ở `shared/lib/api-types.ts`).
- `shared/lib/api-client.ts`: `apiFetch`/`apiData` bọc `fetch` (phần gửi trần ở `http.ts`), đọc `UIApiResponse`/`UIPageResponse`, lỗi problem+json → `ApiError` có `status`, `code`.

### Cache với Cache Components (Next.js 16)

Next.js 16 bật `cacheComponents`: không còn `export const revalidate`; cache bằng `'use cache'` + `cacheLife(...)` ở hàm lấy dữ liệu. Ánh xạ cột "Render" ở [§1](#1-bản-đồ-trang-và-chiến-lược-render):

| Trong bảng §1 | Cách viết |
|---|---|
| ISR revalidate N giây | Hàm dữ liệu `'use cache'` + `cacheLife({ revalidate: N })`; route động (`params`) không có `generateStaticParams` thì Next render lần đầu khi có request rồi giữ trong cache |
| SSR động | Đọc `searchParams`/`params` trong `<Suspense>` |
| Dữ liệu dùng chung ở layout (menu) | Component trong `<Suspense>` gọi `await connection()` trước rồi mới gọi hàm `'use cache'` — để `next build` **không** gọi backend (CI frontend không có backend) |

## 6. SEO (NFR-SEO-01)

- `generateMetadata` cho PLP/PDP: title, description, `canonical` (bỏ tham số filter/sort khỏi canonical), Open Graph image.
- JSON-LD `Product` + `Offer` (giá, availability) + `AggregateRating`; `BreadcrumbList`. *WEB-07*: `catalog/lib/product-structured-data.ts`, `shared/lib/structured-data.ts` (breadcrumb), `shared/components/json-ld.tsx`; `AggregateRating` thêm khi có review thật.
- `sitemap.ts` sinh từ API (category + product đã publish). *WEB-07*: mỗi colorway một URL (canonical riêng), lấy hết qua `/products` cỡ 96, cache 1 ngày; trên ~50.000 URL thì chia nhiều sitemap (`generateSitemaps`). `robots.ts` chặn `/cart`, `/api/`.
- URL thân thiện, ổn định. Đổi slug → 301 redirect.

## 7. Hiệu năng (NFR-PERF-03)

- Ảnh sản phẩm ở `/media/products/<file>` (ADM-02): route handler đọc kho ảnh theo `IMAGE_ORIGIN_URL` lúc chạy, `next/image` thu nhỏ từ đó. Không dùng `images.remotePatterns` vì host bị ghi cứng lúc build (M5 plan D-2).
- `next/image` với ảnh WebP/AVIF, `sizes` đúng theo lưới, ảnh đầu tiên `priority` (LCP).
- Font qua `next/font` (tự host, không layout shift).
- Giữ JS client nhỏ: mặc định Server Component; chỉ thêm `"use client"` cho phần tương tác.
- Đặt kích thước cố định cho ảnh/khung để CLS < 0.1.
- Lighthouse: PR đổi `frontend/` đo PLP và PDP trên bản production trong job E2E. Trung vị năm lần mỗi trang phải đạt Performance ≥ 85 ([cách đo](perf/web-vitals.md), WEB-18).

## 8. Truy cập (NFR-A11Y-01)

- Mọi control dùng được bằng bàn phím; carousel có nút và hỗ trợ phím mũi tên (giống "Use left and right arrow keys…" quan sát được).
- `aria-label` cho icon button (giỏ, tài khoản, menu); size hết hàng có `aria-disabled` và mô tả "hết hàng".
- ⏳ M7 (WEB-23): kiểm tra tự động bằng `@axe-core/playwright` trên luồng mua hàng.

## 9. Thiết kế giao diện

Concept A (UX-02, UX-03) dùng Be Vietnam Pro, nền trắng, chữ `#151412`, nền phụ `#f7f6f3`, viền `#e6e3df`. Màu nhấn đến từ ảnh chiến dịch đường chạy, giá giảm và trạng thái. Chỉ dùng ảnh minh họa riêng, tránh thương hiệu thật.

- `shell` có lề 16 px trên mobile và 5% từ sm. Tiêu đề đậm, chiều cao dòng tối thiểu 1.15 để giữ dấu tiếng Việt.
- Nút chính nền đen, trên ảnh tối dùng nút trắng. Góc cơ sở 2 px, quản trị 3 px. Giữ chấm trạng thái kèm chữ, nút biểu tượng có nhãn, viền focus và hỗ trợ giảm chuyển động.
- Khung quản trị trắng, menu nền ấm. Bảng đơn và sản phẩm ưu tiên mã, tên và trạng thái trên màn hình nhỏ. Mở chi tiết để xem thêm. Bảng kho cuộn trong khung.
- Trên staging, ảnh sản phẩm minh họa do ImageGen tạo dùng luồng ADM-02. Admin xin URL ký sẵn, PUT WebP trực tiếp tới Cloudflare R2, gắn danh sách URL `/media/products/{uuid}.webp` theo phiên bản sản phẩm rồi làm mới cache cửa hàng. Không ghi URL ký sẵn, khóa R2 hay tệp ảnh sản phẩm vào Git.
- Bộ 320 ảnh gồm 8 nhóm × 10 phối màu × 4 vị trí. Các mã cùng nhóm và màu dùng chung ảnh. Hai ảnh sau là ảnh cận. Giữ số ảnh và thứ tự của từng phối màu, ảnh tải lên trước đó và bản chụp trong đơn cũ. Local và CI vẫn dùng SVG từ seed; không phụ thuộc bucket staging. Banner và ảnh danh mục là tài nguyên giao diện.

Liên kết trên thanh điều hướng (logo, tài khoản, yêu thích, giỏ) và chân trang tắt tải trước để tránh lưu chuyển hướng khi khách vừa đăng nhập và giảm cạnh tranh với ảnh đầu trang. Thanh điều hướng dùng biểu tượng tìm kiếm, mở rộng ô nhập khi nhận focus. Escape đóng gợi ý, xóa nội dung rồi rời ô khi trống. Thông báo phí vận chuyển nằm trước chân trang. Lưới danh mục và kết quả tìm kiếm dùng ba cột từ sm, hai cột trên điện thoại. Nhóm xác thực và tra cứu dùng chung `EntryLayout`. Trang thanh toán và chi tiết đơn xếp tóm tắt dưới nội dung trên điện thoại.

Bộ bổ sung trên staging gồm 16 mẫu cho nam, nữ và trẻ em. Mỗi mẫu có ba ảnh riêng trong kho, gắn qua ADM-02. Giá và tồn kho chỉ phục vụ thử nghiệm.

**Bố cục**, theo nghiên cứu của Baymard ([trang chủ và menu](https://baymard.com/blog/ecommerce-navigation-best-practice), [danh sách](https://baymard.com/blog/current-state-product-list-and-filtering), [trang sản phẩm](https://baymard.com/blog/current-state-ecommerce-product-page-ux), [thanh toán](https://baymard.com/blog/current-state-of-checkout-ux)) và cách Shopify dựng trang quản trị ([layout](https://shopify.dev/docs/apps/design/layout)):

- Trang chủ: banner tĩnh một thông điệp (không carousel) → hàng mới → lợi ích → Nam/Nữ/Trẻ em → theo môn → giảm giá → thành viên → bán chạy. Mỗi dải gộp các màu của một mẫu thành một thẻ (`onePerProduct`).
- Danh sách: nhóm con có link ngay dưới tiêu đề; bộ lọc ở cột trái.
- Chi tiết: size là nút, phí giao hàng và cách trả tiền ngay dưới nút mua, gợi ý cùng danh mục ở cuối.
- Giỏ: báo còn thiếu bao nhiêu để được miễn phí giao hàng. Mức 2.000.000 ₫ chép từ cấu hình backend, đổi thì sửa cả `cart-summary.tsx` và `vi.ts`.
- Danh mục đọc xuôi tiếng Việt: lá mang tên đủ nghĩa ("Giày chạy bộ"), tiêu đề ghép lá với gốc ("Giày chạy bộ nam", `trailTitle`). Slug giữ tiếng Anh.
- Đơn hàng, cả phía khách lẫn nhân viên: thanh bốn bước cho biết đơn đang tới đâu (`OrderProgress`).
- `/admin` viết theo **việc phải làm**, không theo tên trong hệ thống:
  - Danh sách đơn, sản phẩm lọc bằng một hàng nút trạng thái (`FilterTabs`), bấm đâu trên dòng cũng mở. Đơn mới tách "trả khi nhận" và "đã trả thẻ".
  - Trang đơn mở đầu bằng "Bước tiếp theo": một câu nói việc cần làm và đúng nút của bước đó.
  - Sản phẩm chưa bán có danh sách "Còn gì để bán được?" (`publishChecks`, cùng luật với backend); nút bán khóa tới khi đủ.
  - Mỗi màu thu gọn thành một dòng (ảnh, giá, số bán được, thiếu gì). Size hay dùng bấm là thêm; chỉnh kho cho thấy trước "Trong kho: 0 → 12".
- `/admin`: khung riêng, thanh trắng trên cùng, menu bên trái nền xám, trang đầu là **Tổng quan** (đơn đang chờ, đơn mới nhất, số sản phẩm, hướng dẫn nhanh). Số đếm lấy từ `totalElements` của danh sách đã lọc vì chưa có API thống kê.

Chỉ ghi lợi ích shop đang làm thật: chưa có đổi trả thì không hứa đổi trả.

## 10. Kiểm thử frontend

| Loại | Công cụ | Ví dụ |
|---|---|---|
| Unit | Vitest | `filters.ts` parse/serialize, `money.ts` |
| Component | Testing Library | `SizeSelector` không cho chọn size hết hàng |
| E2E | Playwright | Luồng guest: PLP → lọc size → PDP → Add to Bag → Checkout COD; thẻ test của Stripe chạy tay trước khi phát hành ([09 §5](09-testing-strategy.md#5-kịch-bản-e2e-playwright)) |
| Visual (tùy chọn) | Playwright screenshot | Card, PDP |
