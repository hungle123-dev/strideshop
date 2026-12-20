# 06 — Thiết kế API

| | |
|---|---|
| **Đọc trước** | [G4.01 REST API](file:///D:/LearningSE/Lessons/gd4-backend/01-rest-api.md), [G4.02 OpenAPI](file:///D:/LearningSE/Lessons/gd4-backend/02-openapi-grpc-graphql.md), [G4.12 Idempotency](file:///D:/LearningSE/Lessons/gd4-backend/12-idempotency-retry.md) |
| **Nguồn sự thật** | Code: springdoc sinh OpenAPI từ controller, bản chụp ở `frontend/openapi.json` (`OpenApiExportIT` đỏ nếu bản chụp cũ). Tài liệu này mô tả **quy ước** và **danh mục**; endpoint ghi ⏳ là chưa có. |

## 1. Quy ước chung

| Mục | Quy ước |
|---|---|
| Base path | `/api/v1` (version trong URL, tăng major khi phá vỡ tương thích) |
| Tài nguyên | Danh từ số nhiều, kebab-case: `/products`, `/cart/items`, `/me/addresses` |
| Định dạng | JSON, `camelCase`, thời gian ISO-8601 UTC (`2026-12-10T13:58:38Z`) |
| Vỏ response | Một đối tượng hoặc danh sách không phân trang: `{ "data": … }` (`UIApiResponse`). Danh sách phân trang: `UIPageResponse` phẳng (§2). Lỗi: `problem+json`, không bọc (§3). Controller đổi View sang `uidto/response/…Response` trước khi trả |
| Tiền | `{ "amount": 1500000, "currency": "VND" }` — số nguyên đơn vị nhỏ nhất; web tự định dạng |
| Xác thực | `Authorization: Bearer <accessToken>`; refresh token trong cookie HttpOnly, `Path=/api/v1/auth` |
| Giỏ hàng | Khách vãng lai: cookie HttpOnly `cart_id`. Đã đăng nhập: theo tài khoản trong access token, bỏ qua cookie |
| Tracing | Request có thể gửi `X-Request-Id`; response luôn trả `X-Request-Id` |
| Idempotency | Header `Idempotency-Key` (UUID) bắt buộc cho `POST /checkout/orders` và `POST /admin/skus/{id}/stock-adjustments`. Hủy đơn (ORD-09) không cần header này: gọi lại thì trạng thái đơn chặn (409), và hoàn tiền dùng idempotency key của Stripe `refund-<PaymentIntent>` ([ADR-0013](adr/0013-refund-on-cancel.md)) |
| Concurrency | Tài nguyên admin trả `version`; cập nhật gửi lại `version` trong body → 409 `CONCURRENT_MODIFICATION` nếu đã bị người khác sửa (ADM-01, thay `ETag`/`If-Match`: cùng một cách báo với mọi xung đột khác) |

### Mã HTTP

| Mã | Khi nào |
|---|---|
| 200 / 201 / 204 | OK / Đã tạo (kèm `Location`) / Không có nội dung |
| 400 | Sai định dạng, validation |
| 401 / 403 | Chưa đăng nhập / Không có quyền |
| 404 | Không tìm thấy (hoặc không có quyền xem — tránh lộ tồn tại) |
| 409 | Xung đột nghiệp vụ: hết hàng, chuyển trạng thái sai |
| 422 | Idempotency key dùng lại với body khác |
| 429 | Vượt rate limit, kèm `Retry-After` (REV-08: nginx staging chặn theo IP cho đặt đơn, các trang đăng nhập và tra cứu đơn (ORD-13), mã `TOO_MANY_REQUESTS`; theo tài khoản ⏳ M7) |
| 500 | Lỗi hệ thống — không lộ stack trace |
| 503 | Tạm thời chưa trả lời được (cổng thanh toán, kho ảnh); gọi lại sau |

## 2. Phân trang, lọc, sắp xếp

```
GET /api/v1/products?category=men-shoes&gender=MEN&size=42&color=black,white
                    &priceMin=1000000&priceMax=3000000&sport=running&onSale=true
                    &sort=price_asc&page=1&pageSize=48
```

```json
{
  "number": 1, "size": 48, "totalElements": 1447, "totalPages": 31, "numberOfElements": 48,
  "content": [
    {
      "colorwayCode": "TC3189",
      "productSlug": "evo-runner-2",
      "name": "Evo Runner 2",
      "line": "PERFORMANCE",
      "gender": "MEN",
      "imageUrl": "https://cdn.strideshop.dev/p/TC3189/1.webp",
      "hoverImageUrl": "https://cdn.strideshop.dev/p/TC3189/2.webp",
      "price": { "list": { "amount": 3500000, "currency": "VND" },
                 "sale": { "amount": 2800000, "currency": "VND" },
                 "discountPercent": 20 },
      "colorCount": 9,
      "badges": ["NEW"],
      "rating": { "average": 4.5, "count": 182 },
      "soldOut": false
    }
  ]
}
```

Cài đặt ở CAT-05/CAT-06 và SRCH-02 (module `search`, [ADR-0008](adr/0008-search-read-model.md), [ADR-0017](adr/0017-search-in-postgresql.md)):

| Tham số | Ý nghĩa |
|---|---|
| `q` | Từ khóa (FR-SRCH-05, SRCH-02): khớp tên sản phẩm, dòng, tên màu và nhãn màu tiếng Việt ("đen"), tên danh mục trên đường đi, môn ("chạy bộ"). Không phân biệt hoa thường, gõ không dấu như có dấu (D-10). Mọi từ phải khớp; từ gõ sai nhẹ được thay bằng tối đa 3 từ gần nhất có trong cửa hàng ("runer" → "runner"); từ không giống từ nào → danh sách rỗng. Rỗng hoặc chỉ khoảng trắng = không tìm theo chữ; dài quá 100 ký tự → 400. Thứ tự vẫn theo `sort` |
| `category` | Slug danh mục, lấy cả cây con (`men` gồm `men-shoes`, `men-shoes-running`…). Slug không tồn tại → danh sách rỗng |
| `gender`, `line`, `color`, `sport`, `size` | Nhiều giá trị: `color=black,white` hoặc lặp `color=black&color=white`; trong một tham số là OR, giữa các tham số là AND. `gender`/`line` không phân biệt hoa thường, giá trị lạ → 400 |
| `size` | **Cỡ giày/áo**, chỉ giữ colorway còn hàng (`available > 0`) ở ít nhất một size được chọn |
| `priceMin`, `priceMax` | Theo giá hiệu lực (giá sale nếu có), số nguyên đơn vị nhỏ nhất; âm hoặc `priceMin > priceMax` → 400 |
| `onSale` | `true` = chỉ colorway đang sale |
| `sort` | `newest` (mặc định), `price_asc`, `price_desc`, `top_sellers`; luôn thêm id làm khoá phụ để thứ tự cố định giữa các trang. `top_sellers` theo số đôi đã bán của phối màu: cộng khi đặt COD hoặc trả xong thẻ, trừ khi đơn đó bị hủy (REV-06). Giá trị khác → 400 |
| `page`, `pageSize` | Trang **bắt đầu từ 1**; `page < 1` → trang đầu. `pageSize` mặc định 48, vượt 96 thì hạ về 96, `≤ 0` thì về 20 — kẹp lại chứ không báo lỗi (`UIPageRequestInput`). Tên `pageSize` (không phải `size`) vì `size` đã là cỡ giày |

Phần khớp chữ của `q` đọc chỉ mục `search.listing`, làm mới mỗi phút: sản phẩm vừa đổi tên có thể chưa tìm được bằng tên mới trong tối đa 1 phút. Trang, tổng số, giá, hết hàng vẫn đọc dữ liệu thật.

Chỉ colorway của sản phẩm `PUBLISHED`. Thẻ có `badges` (badge gán tay + `NEW` nếu phát hành ≤ 30 ngày), `soldOut` (không size nào còn hàng), `rating` (lấy từ cột tổng hợp; review thật ⏳ M6b).

### 2.1. Số đếm bộ lọc — `GET /api/v1/products/facets`

FR-SRCH-06, SRCH-02. Request riêng, cùng tham số lọc với `/products` (`category`, `q`, `gender`, `line`, `color`, `sport`, `size`, `priceMin`, `priceMax`, `onSale`); `sort`, `page`, `pageSize` bị bỏ qua. Trang gọi song song với `/products`, nên đếm chậm không làm chậm danh sách.

```json
{
  "data": {
    "gender": [ { "value": "MEN", "count": 812 }, { "value": "WOMEN", "count": 640 } ],
    "line":   [ { "value": "PERFORMANCE", "count": 530 } ],
    "sport":  [ { "value": "running", "count": 402 } ],
    "color":  [ { "value": "black", "count": 310 }, { "value": "white", "count": 12 } ],
    "size":   [ { "value": "42", "count": 288 } ]
  }
}
```

- Mỗi nhóm **bỏ qua chính bộ lọc của nó** (D-9): `color=black` vẫn trả số của `white`, đếm theo các bộ lọc còn lại, để khách đổi ý. Các nhóm khác chỉ đếm hàng màu đen.
- `value` viết như tham số lọc nhận. Chỉ có giá trị đếm được ít nhất 1; trong một nhóm sắp theo số giảm dần, rồi theo `value`. `size` chỉ đếm size còn hàng.
- Số đếm trễ tối đa 1 phút so với catalog và tồn kho (chỉ mục làm mới mỗi phút). Khi không có `q`, kết quả được nhớ thêm 60 giây (`strideshop.search.facet-cache-ttl`). Vì vậy ngay sau khi tồn kho đổi, số trên bộ lọc có thể lệch một chút với `totalElements` của danh sách.
- `q` không khớp gì → mọi nhóm rỗng. Lỗi tham số như `/products` (400 `VALIDATION_FAILED`).

## 3. Định dạng lỗi

Dùng `application/problem+json` (RFC 9457), Spring Boot hỗ trợ sẵn `ProblemDetail` (bật bằng `spring.mvc.problemdetails.enabled`).

```json
{
  "type": "https://strideshop.dev/errors/insufficient-stock",
  "title": "Insufficient stock",
  "status": 409,
  "detail": "…",
  "instance": "/api/v1/checkout/orders",
  "code": "INSUFFICIENT_STOCK",
  "requestId": "01JF6Z...",
  "shortages": [
    { "skuId": "…", "requested": 2, "available": 1 }
  ]
}
```

Cài đặt: `common/web/GlobalExceptionHandler` (CAT-08). Quy tắc điền các trường:

| Trường | Giá trị |
|---|---|
| `code` | Mã ổn định; frontend chỉ dựa vào trường này |
| `type` | `https://strideshop.dev/errors/` + `code` viết thường, `_` thành `-` |
| `title` | `code` thành câu: `INSUFFICIENT_STOCK` → `Insufficient stock` |
| `detail` | Message của exception nghiệp vụ; lỗi 500 chỉ ghi câu chung, không lộ message/stack trace |
| `instance` | Path của request |
| `requestId` | Giống header `X-Request-Id` (client gửi thì dùng lại nếu hợp lệ `[A-Za-z0-9._-]{1,64}`, không thì server sinh UUID) |
| `errors` | Chỉ có khi validate sai: `[{ "field": "quantity", "message": "must be greater than 0" }]` |

HTTP status suy từ loại exception, không khai báo từng mã:

| Exception nghiệp vụ kế thừa | Status | Ví dụ mã |
|---|---|---|
| `ValidationException` | 400 | `VALIDATION_FAILED`, `INVALID_IMAGE`, `INVALID_STOCK_ADJUSTMENT`, `INVALID_PRICE`, `ORDER_TOTAL_MISMATCH`, `PROMO_CODE_INVALID`, `PROMO_CODE_EXPIRED`, `PASSWORD_TOO_COMMON`, `RESET_TOKEN_INVALID`, `IDEMPOTENCY_KEY_REQUIRED`, `INVALID_WEBHOOK_SIGNATURE` |
| `UnauthenticatedException` | 401 | `UNAUTHENTICATED`, `INVALID_CREDENTIALS`, `SESSION_ENDED` |
| `ForbiddenException` | 403 | `FORBIDDEN`, `ORIGIN_NOT_ALLOWED` |
| `ResourceNotFoundException` | 404 | `PRODUCT_NOT_FOUND`, `CATEGORY_NOT_FOUND`, `COLORWAY_NOT_FOUND`, `SKU_NOT_FOUND`, `CART_ITEM_NOT_FOUND`, `ORDER_NOT_FOUND`, `ADDRESS_NOT_FOUND` |
| `UnprocessableException` | 422 | `IDEMPOTENCY_KEY_REUSED` |
| `ResourceConflictException` | 409 | `REQUEST_IN_PROGRESS`, `PRODUCT_SLUG_TAKEN`, `CATEGORY_SLUG_TAKEN`, `DUPLICATE_COLORWAY`, `DUPLICATE_SIZE`, `PRODUCT_NOT_PUBLISHABLE`, `COLORWAY_NOT_READY`, `IMAGE_NOT_UPLOADED`, `OUT_OF_STOCK`, `INSUFFICIENT_STOCK`, `RESERVATION_NOT_ACTIVE`, `RESERVATION_NOT_COMMITTED`, `PROMO_CODE_EXHAUSTED`, `ORDER_INVALID_TRANSITION`, `ORDER_NOT_PAYABLE`, `CART_EMPTY`, `CART_ITEM_UNAVAILABLE`, `CART_CHANGED`, `PRICE_CHANGED`, `PAYMENT_CLOSED`, `PAYMENT_INVALID_TRANSITION`, `RETURN_WINDOW_EXPIRED`, `CART_LINE_LIMIT_EXCEEDED`, `EMAIL_TAKEN`, `REFRESH_RACED`, `ADDRESS_BOOK_FULL` |
| `ServiceUnavailableException` | 503 | `IMAGE_STORAGE_UNAVAILABLE` (kho ảnh), `PAYMENT_PROVIDER_UNAVAILABLE` (cổng thanh toán lỗi/quá giờ; gọi lại sau), `PAYMENT_NOT_SETTLED` (khách hủy đơn chờ mà chưa rõ tiền có về không) |

Hai request cùng sửa một bản ghi (cột `version` không khớp, optimistic lock) → 409 `CONCURRENT_MODIFICATION`: client tải lại rồi thử lại (TD-08).

Lỗi kỹ thuật (không có exception nghiệp vụ) lấy mã theo status: JSON hỏng, sai kiểu hay thiếu tham số, vi phạm `@Valid` → 400 `VALIDATION_FAILED`; không có route → 404 `NOT_FOUND` (chưa đăng nhập thì 401: ngoài các URL công khai, không nói cho người lạ biết cái gì có, cái gì không); sai method → 405 `METHOD_NOT_ALLOWED`; `Accept` không đáp ứng được → 406 `NOT_ACCEPTABLE`; body quá lớn → 413 `PAYLOAD_TOO_LARGE`; sai `Content-Type` → 415 `UNSUPPORTED_MEDIA_TYPE`; lỗi không lường trước → 500 `INTERNAL_ERROR`; chính framework báo 503 → `SERVICE_UNAVAILABLE`.

Lỗi nghiệp vụ có thể mang thêm dữ liệu cùng cấp với `code` (`DomainException.details()`), ví dụ `shortages` của `INSUFFICIENT_STOCK`, `skuIds` của `CART_ITEM_UNAVAILABLE`, `expectedTotal` và `total` của `PRICE_CHANGED`.

Bảng trên cùng đoạn "lỗi kỹ thuật" là toàn bộ danh mục mã, frontend dựa vào đó để hiển thị; mã mới thì thêm vào dòng của nhánh nó kế thừa. Dành cho mốc sau, chưa có trong code: `ACCOUNT_LOCKED`, `RATE_LIMITED` (⏳ M7), `DROP_NOT_STARTED`, `DROP_LIMIT_REACHED` (⏳ M8).

## 4. Danh mục endpoint

### 4.1. Public — Catalog & Search

| Method | Path | Mô tả | FR |
|---|---|---|---|
| GET | `/categories/tree` | Cây danh mục (menu) | CAT-01 |
| GET | `/products` | PLP: tìm (`q`), lọc, sắp xếp, phân trang | SRCH-01..05 |
| GET | `/products/facets` | Số đếm của bộ lọc, cùng tham số với `/products` (§2.1) | SRCH-06 |
| GET | `/products/{colorwayCode}` | PDP: product + colorway hiện tại + danh sách colorway khác + size + tồn kho dạng `IN_STOCK/LOW/OUT` | CAT-02..07 |
| GET | `/products/{colorwayCode}/related` | ⏳ M6: sản phẩm liên quan | CAT-09 |
| GET | `/products/cards?code=AERO1,AERO2` | Trả thẻ sản phẩm cho 1–100 mã phối màu. Chỉ trả phối màu công khai của sản phẩm đang bán. Trang yêu thích sắp xếp lại theo thứ tự lưu | WISH-01 |
| GET | `/search/suggestions?q=` | Gợi ý khi gõ (SRCH-03): tối đa 8 sản phẩm, mỗi sản phẩm một phối màu (phối màu khớp chữ, đứng đầu trước), bán chạy trước. Mọi từ khách gõ là **đầu từ** (`giay ch` khớp "Giày chạy bộ"), không phân biệt dấu; không sửa lỗi gõ. Dưới 2 ký tự → `data: []`; quá 100 → 400. Trả `UIApiResponse<[{ colorwayCode, productSlug, name, colorName, imageUrl, price }]>` | SRCH-07 |
| GET | `/products/{productSlug}/reviews?page=` | ⏳ M6b: đánh giá | REV-01 |

`GET /categories/tree` trả `data` là mảng nút gốc, con sắp theo `sort_order` (bằng nhau thì theo tên), danh mục chưa có sản phẩm vẫn có mặt; header `Cache-Control: max-age=300, public`:

```json
{ "data": [
  { "id": "…", "slug": "men", "name": "Men", "path": "men", "children": [
    { "id": "…", "slug": "men-shoes", "name": "Shoes", "path": "men/shoes", "children": [] }
  ] }
] }
```

> PDP **không trả số lượng tồn kho chính xác** cho khách (tránh lộ dữ liệu kinh doanh, tránh bot), chỉ trả mức `IN_STOCK | LOW | OUT` mỗi size. CAT-09 giữ `OUT` cho size hết hàng. Nếu phối màu có dưới 5 size còn hàng hoặc tổng dưới 10 đôi khả dụng sau khi trừ giữ chỗ, các size mua được trả `LOW`. Trên PDP, lấy gợi ý bằng API danh sách theo `category` và `line`, loại slug hiện tại và lấy tối đa 4 mẫu khác nhau.

`GET /products/{colorwayCode}` (CAT-04). Mã không tồn tại, sản phẩm `DRAFT` hoặc `ARCHIVED` → 404 `PRODUCT_NOT_FOUND`. Size sắp theo `sortOrder` (40 < 40 2/3 < 41); SKU chưa có tồn kho là `OUT`; `LOW` đã có trong enum nhưng ngưỡng đang là 0 nên chưa bao giờ trả ra, bật ở M6 (FR-CAT-06). Không cache vì tồn kho đổi liên tục.

```json
{ "data": {
  "productSlug": "mesa-classic", "name": "Mesa Classic", "description": "Đế cao su, mũi da lộn.",
  "line": "HERITAGE", "gender": "UNISEX", "categoryId": "…", "attributes": { "sport": "lifestyle" },
  "colorway": {
    "code": "TC75806", "colorName": "Arctic White",
    "images": ["https://cdn.strideshop.dev/p/TC75806/1.webp"],
    "price": { "list": { "amount": 2500000, "currency": "VND" },
               "sale": { "amount": 2000000, "currency": "VND" }, "discountPercent": 20 },
    "badges": ["NEW", "TRENDING"],
    "sizes": [ { "skuId": "…", "label": "40", "availability": "IN_STOCK" },
               { "skuId": "…", "label": "40 2/3", "availability": "OUT" } ]
  },
  "otherColorways": [ { "code": "TC75807", "colorName": "Midnight Black", "imageUrl": "https://…/1.webp" } ]
} }
```

### 4.2. Cart

| Method | Path | Mô tả |
|---|---|---|
| GET | `/cart` | Giỏ hiện tại, giá tính lại, mức tồn kho từng dòng (`stock`, FR-CART-05, CART-03) |
| POST | `/cart/items` | `{ "skuId": "<uuid>", "quantity": 1 }` — cộng dồn nếu đã có (BD-06) |
| PATCH | `/cart/items/{skuId}` | `{ "quantity": 2 }` — đặt lại số lượng 1–5 |
| DELETE | `/cart/items/{skuId}` | Xóa dòng; không có → 404 `CART_ITEM_NOT_FOUND` |
| POST | `/cart/merge` | Đưa giỏ vãng lai (cookie) vào tài khoản; cần đăng nhập |
| GET | `/cart/count` | Số lượng cho mini-cart (nhẹ, cache được ở client) |
| POST, DELETE | `/cart/promo-code` | ⏳ M6b: áp mã, bỏ mã |

Đã làm ở CART-01 (guest, M2):

- Giỏ định danh bằng cookie `cart_id` (HttpOnly, `SameSite=Lax`, `Path=/`, 30 ngày, đặt lại ở mỗi lần thêm; `Secure` bật bằng `strideshop.web.cookie-secure`, dùng chung cho mọi cookie của server). Lần thêm đầu tạo giỏ; chưa có cookie, cookie sai hoặc giỏ đã mất → giỏ rỗng (BD-07). Mọi response `Cache-Control: no-store`.
- `GET /cart`, `POST /cart/items`, `PATCH`, `DELETE` trả `{ "data": { "lines": [...], "totalQuantity": 3, "subtotal": { "amount": 8400000, "currency": "VND" }, "maxQuantityPerLine": 5 } }`; `maxQuantityPerLine` là giới hạn BD-06 để frontend không chép hằng số; mỗi dòng: `skuId`, `quantity`, `available`, `productSlug`, `productName`, `colorwayCode`, `colorName`, `sizeLabel`, `imageUrl`, `unitPrice` (giá hiệu lực hiện tại), `listPrice`, `lineTotal`, `stock` (`IN_STOCK`, `SHORT`, `OUT`), `maxQuantity` (REV-07: số chọn được, `min(5, còn bán)`, không bao giờ là số tồn thật; `0` khi hết hoặc không còn bán). Sản phẩm bị gỡ: `available: false`, các trường thông tin `null`, không tính vào `subtotal`. Không trả id giỏ trong body. `restored` (REV-08, thường là `null`): `{ "orderNumber": "SS-2026-000123", "capped": false }` khi hàng của một đơn chưa trả vừa về giỏ (hết hạn, hoặc khách bấm hủy, đổi cách trả); `capped: true` nếu có dòng bị cắt về `maxQuantityPerLine`. Thêm, đổi, xóa dòng thì `restored` về `null`. Khách vãng lai đã đăng nhập và gộp giỏ thì hàng về giỏ tài khoản.
- `GET /cart/count` → `{ "data": { "count": 3 } }` (tổng đơn vị).
- Lỗi: 400 `VALIDATION_FAILED` (thiếu `skuId`, `quantity` ngoài 1–5), 404 `SKU_NOT_FOUND` (SKU không có/chưa publish), 404 `CART_ITEM_NOT_FOUND`, 409 `CART_LINE_LIMIT_EXCEEDED` (cộng dồn vượt 5, BD-06), 409 `OUT_OF_STOCK` (`POST /cart/items` với SKU đang hết hàng, FR-CAT-05; giỏ không giữ hàng nên còn hàng lúc thêm vẫn có thể thiếu lúc đặt → `INSUFFICIENT_STOCK`).

Đã làm ở CART-03 (M4, FR-CART-05):

- Mỗi dòng còn bán có thêm `stock`: kho có đủ cho **số lượng đang ở giỏ** không. `IN_STOCK` đủ; `SHORT` còn hàng nhưng ít hơn số lượng đó (giảm thì có thể mua); `OUT` hết. Dòng ngừng bán (`available: false`) có `stock: null`. Có ở mọi response trả giỏ (`GET /cart`, thêm, sửa, xóa, gộp), nên sửa số lượng xong là thấy cờ mới.
- Chỉ là **mức**, không có con số tồn ([08 §4](08-security.md#4-threat-model-stride--luồng-checkout)). Cả giỏ hỏi kho một lần (`CheckStockUseCase` của `inventory`).
- Chỉ là ảnh chụp lúc đọc, giỏ vẫn không giữ hàng (BD-01): đủ lúc xem vẫn có thể thiếu lúc đặt → 409 `INSUFFICIENT_STOCK` như cũ. Web khóa nút "Thanh toán" khi còn dòng `SHORT`/`OUT`.

Đã làm ở CART-05 (member, M4):

- Có access token thì mọi API giỏ và checkout dùng giỏ của tài khoản, **không** đọc cookie `cart_id`, cũng không đặt cookie này. Giỏ đã thuộc tài khoản thì không mở được bằng `cart_id`: gửi cookie cũ sau khi đăng xuất chỉ thấy giỏ rỗng (D-7).
- `POST /cart/merge`, không body, gọi ngay sau khi đăng nhập → `{ "data": { "cart": { … như GET /cart }, "cappedSkuIds": ["<uuid>"] } }`. `cappedSkuIds` là các SKU bị cắt về `maxQuantityPerLine`. Tài khoản chưa có giỏ thì nhận luôn giỏ vãng lai (giữ nguyên id); có rồi thì cộng vào và xóa giỏ vãng lai. Response luôn xóa cookie `cart_id`.
- Gọi lại, hoặc gọi khi không có giỏ vãng lai: 200, không cộng thêm gì. Chưa đăng nhập: 401. Đua với request khác mà sau 5 lần thử vẫn thua: 409 `CONCURRENT_MODIFICATION`, chưa gộp gì, gọi lại được.

### 4.3. Checkout & Orders

| Method | Path | Mô tả | Auth |
|---|---|---|---|
| POST | `/checkout/quote` | Tính thử tổng tiền với địa chỉ + phương thức ship | Guest/Member |
| POST | `/checkout/orders` | Đặt hàng (reserve + tạo đơn, chỉ ghi DB). **Idempotency-Key bắt buộc** | Guest/Member |
| POST | `/checkout/orders/{orderNumber}/payment` | Đơn thẻ: lấy `clientSecret` của PaymentIntent (tạo lần đầu, đọc lại các lần sau) | Chủ đơn, hoặc cookie `order_access` với đơn guest |
| GET | `/checkout/orders/{orderNumber}` | Trang xác nhận của đơn vừa đặt (M3 plan D-10) | Chủ đơn, hoặc cookie `order_access` với đơn guest |
| POST | `/checkout/orders/{orderNumber}/cancel` | Bỏ đơn **chưa trả** ("Đổi cách thanh toán", "Hủy"; REV-07): hàng về lại giỏ. Đơn đã trả hoặc COD: 409 | Chủ đơn, hoặc cookie `order_access` với đơn guest |
| GET | `/checkout/shipping-policy` | Phí giao hàng và mức miễn phí, đúng con số server tính (REV-07, U-12); `Cache-Control: max-age=300, public` | Ai cũng gọi được |
| GET | `/orders` | Lịch sử đơn | Member |
| GET | `/orders/{orderNumber}` | Chi tiết đơn | Member (chủ đơn) |
| POST | `/orders/{orderNumber}/cancel` | Hủy đơn | Member (chủ đơn) |
| POST | `/orders/lookup` | Tra cứu đơn bằng mã đơn + email (ORD-13, FR-ORD-05, BD-15), trang `/orders/lookup` | Public |
| POST | `/webhooks/stripe` | Nhận sự kiện Stripe, xác thực chữ ký `Stripe-Signature` | Stripe |

**Đơn của tôi** (ORD-08)

- `GET /orders?page=1&pageSize=10` → `UIPageResponse`, mới nhất trước: `{ "number": 1, "size": 10, "totalElements": 3, "totalPages": 1, "numberOfElements": 3, "content": [ { "orderNumber": "SS-2026-000123", "status": "CONFIRMED_COD", "paymentMethod": "COD", "placedAt": "…", "total": { … }, "productName": "Evo Runner", "imageUrl": "…", "totalQuantity": 3 } ] }`. `productName`, `imageUrl` là của dòng hàng đầu tiên.
- `GET /orders/{orderNumber}` → cùng body với `GET /checkout/orders/{orderNumber}`, gồm `statusHistory: [ { "status": "PENDING_PAYMENT", "at": "…" }, … ]` (cũ nhất trước; ghi chú nội bộ không trả ra) và `refundStatus`: `NONE` (không có gì để hoàn), `PENDING` (đã hủy, đang hoàn tiền), `REFUNDED` (ORD-09).
- `POST /orders/lookup` (ORD-13) body `{ "orderNumber": "SS-2026-000123", "email": "lan@example.com" }` → `200` cùng body chi tiết đơn như `GET /orders/{n}`, nhưng che bớt (BD-15): `email` `l***@example.com`, `shippingAddress.fullName` `T. T. Lan`, `phone` `09******67`, `line1`, `line2`, `ward` để trống (giữ quận, tỉnh). Không cần đăng nhập; đơn của tài khoản cũng theo luật này. `Cache-Control: no-store`. Dùng POST để email không nằm trong URL và log truy cập. Email so sau khi chuẩn hóa (bỏ khoảng trắng, chữ thường).
  - 404 `ORDER_NOT_FOUND`: không có đơn, mã sai dạng, email sai: **cùng một** câu trả lời, để đoán mò không biết đơn có tồn tại không (D-8).
  - 400 `VALIDATION_FAILED`: thiếu mã hoặc email. 429 `TOO_MANY_REQUESTS`: staging quá 10 lần/phút mỗi IP.
- `POST /orders/{orderNumber}/cancel` (ORD-09, FR-ORD-06), không body → `200` cùng body chi tiết đơn, đơn đã `CANCELLED`; đơn đã trả thẻ thì `refundStatus` là `REFUNDED`, hoặc `PENDING` nếu cổng lỗi lúc đó hay khoản hoàn còn đang xử lý ở cổng (job thử lại, lùi dần từ 1 phút tới mỗi ngày, PAY-01). REV-08: chỉ ghi `REFUNDED` khi cổng báo tiền đã hoàn xong (Stripe `succeeded`); Stripe báo hoàn hỏng thì lần sau tạo lần hoàn mới, hỏng 3 lần thì dừng, ghi log lỗi `payment.refund.gave-up` để người xử lý. Hủy được khi đơn `PENDING_PAYMENT`, `PAID`, `CONFIRMED_COD`. Lỗi:
  - 404 `ORDER_NOT_FOUND`: không có đơn, hoặc đơn của người khác.
  - 409 `ORDER_INVALID_TRANSITION`: đơn đã xử lý, đã giao, đã hủy, đã hết hạn.
  - 409 `CONCURRENT_MODIFICATION`: request khác (lần bấm hủy khác, nhân viên xử lý đơn) đổi đơn đúng lúc đó. Tải lại đơn để biết kết quả.
  - 503 `PAYMENT_NOT_SETTLED`: đơn thẻ đang chờ mà chưa rõ tiền có về không (cổng đang xử lý, cổng lỗi, khách vừa mở bước trả). Đơn không đổi, thử lại sau ít phút.
- Chủ đơn lấy từ access token. Đơn của người khác, đơn guest, mã không có đều là 404 `ORDER_NOT_FOUND`, không phân biệt được. Chưa đăng nhập: 401.

**Staff xử lý đơn** (ORD-10, FR-ORD-07, FR-ORD-09). Chỉ `STAFF`, `ADMIN`; member 403, chưa đăng nhập 401.

- `GET /admin/orders?status=PAID&from=2026-12-16&to=2026-12-16&q=…&page=1&pageSize=20` → `UIPageResponse`, mới nhất trước: `content: [ { "orderNumber", "status", "paymentMethod", "placedAt", "total", "email", "recipientName", "totalQuantity" } ]`. Mọi tham số lọc đều tùy chọn. `from`, `to` là ngày `yyyy-MM-dd` **theo giờ cửa hàng** (`Asia/Ho_Chi_Minh`), tính cả hai đầu. `q` (REV-07, U-6) khớp **đúng** mã đơn, email hoặc số điện thoại (chuẩn hóa như lúc lưu đơn); chữ khác không khớp đơn nào. Trạng thái hay ngày sai định dạng: 400.
- `GET /admin/orders/{orderNumber}` (WEB-16) → `{ "order": { …như GET /orders/{n} }, "trackingNo": "", "history": [ { "status", "at", "byStaff", "note" } ], "nextSteps": ["SHIPPED", "CANCELLED"] }`. `note` là ghi chú nội bộ (lý do hủy, mã thanh toán), không có ở API của khách. `nextSteps` là đúng những giá trị `to` mà `transitions` nhận từ trạng thái hiện tại; rỗng khi đơn chờ tiền hoặc đã kết thúc. Không có đơn, mã sai định dạng: 404 `ORDER_NOT_FOUND`.
- `POST /admin/orders/{orderNumber}/transitions` body `{ "to": "PROCESSING" | "SHIPPED" | "DELIVERED" | "CANCELLED", "from": "PROCESSING", "trackingNo": "…", "reason": "…" }` → `200` cùng body chi tiết đơn như `GET /orders/{n}`. `SHIPPED` cần `trackingNo`, `CANCELLED` cần `reason` và `from` (thiếu: 400 `VALIDATION_FAILED`). `from` là trạng thái đang hiện trên màn hình (WEB-16): đơn đã đi tiếp thì 409 `CONCURRENT_MODIFICATION`, không hủy nhầm đơn vừa gửi đi; các bước khác gửi hay không cũng được. Hủy thì hàng về kho, đơn đã trả thẻ thì hoàn tiền như ORD-09 (`refundStatus`). Hủy đơn `SHIPPED` nghĩa là staff xác nhận hàng **đã về tới kho** (BD-17). Không gửi `Idempotency-Key`: gọi lại thì trạng thái đơn chặn. Lỗi:
  - 404 `ORDER_NOT_FOUND`.
  - 409 `ORDER_INVALID_TRANSITION`: không đi được từ trạng thái hiện tại (bỏ bước, đơn đã kết thúc), hoặc hủy đơn còn chờ tiền: đơn đó tự hết hạn hoặc khách hủy, sau khi hỏi cổng thanh toán.
  - 409 `CONCURRENT_MODIFICATION`: staff khác hoặc khách đổi đơn đúng lúc đó, hoặc đơn không còn ở `from`.
- Đặt đơn khi đã đăng nhập: đơn thuộc tài khoản, `shippingFee` bằng 0 (FR-CHK-10), **không** có cookie `order_access`. Đăng xuất trên máy chung thì người sau không mở được đơn.

**Tính thử tổng tiền** (ORD-02)

```http
POST /api/v1/checkout/quote
Cookie: cart_id=…
Content-Type: application/json

{ "shippingMethod": "STANDARD" }
```

```json
200 OK
Cache-Control: no-store
{ "data": {
  "lines": [ { "skuId": "…", "productName": "Evo Runner", "colorName": "Midnight Black", "sizeLabel": "42",
               "imageUrl": "…", "unitPrice": { "amount": 1000000, "currency": "VND" }, "quantity": 1,
               "lineTotal": { "amount": 1000000, "currency": "VND" } } ],
  "shippingMethod": "STANDARD",
  "subtotal": { "amount": 1000000, "currency": "VND" },
  "discount": { "amount": 0, "currency": "VND" },
  "shippingFee": { "amount": 30000, "currency": "VND" },
  "total": { "amount": 1030000, "currency": "VND" },
  "cartVersion": 7 } }
```

`cartVersion` là phiên bản của giỏ đã ra các dòng trên (REV-07): đặt đơn gửi lại nó.

- Giỏ lấy từ cookie (khách vãng lai) hoặc từ tài khoản, giá là giá hiện tại của catalog (giá sale nếu có), phí giao hàng theo `strideshop.pricing.shipping` (miễn phí từ 2.000.000 ₫, dưới đó 30.000 ₫ — M3 plan D-5). Thành viên đang đăng nhập được miễn phí giao hàng (FR-CHK-10). Chưa có mã giảm giá (⏳ M6b). Chỉ có `STANDARD`.
- Lỗi: 400 `VALIDATION_FAILED` (thiếu/sai `shippingMethod`), 409 `CART_EMPTY` (không có giỏ hoặc giỏ rỗng), 409 `CART_ITEM_UNAVAILABLE` (giỏ có sản phẩm đã ngừng bán, BD-08), 409 `INSUFFICIENT_STOCK` (REV-08: kho hiện không đủ cho một dòng, body `shortages` như lúc đặt đơn; báo giá không giữ hàng nên đủ lúc này vẫn có thể thiếu lúc đặt).

**Request đặt hàng**

```http
POST /api/v1/checkout/orders
Idempotency-Key: 7d4f1c1e-0b5a-4a0e-9a53-6a7c2b0f2d11
Content-Type: application/json

{
  "email": "guest@example.com",
  "shippingAddress": { "fullName": "Nguyen Van A", "phone": "0900000000",
                       "line1": "1 Đường ABC", "ward": "…", "province": "…" },
  "shippingMethod": "STANDARD",
  "paymentMethod": "CARD",
  "expectedTotal": { "amount": 2830000, "currency": "VND" },
  "expectedCartVersion": 7
}
```

Lưu ý: **không gửi danh sách sản phẩm hay giá từng dòng** — server lấy từ giỏ và tự tính (FR-CHK-09). `expectedTotal` (bắt buộc, ORD-11) là `total` của `/checkout/quote` mà khách đang thấy lúc bấm đặt: server chỉ đem so với tổng tự tính, không dùng để tính (BD-12). `expectedCartVersion` (bắt buộc, REV-07) là `cartVersion` của cùng báo giá: đơn đúng là giỏ khách đang nhìn. Hai điều kiện cho hai bài toán khác nhau: giỏ không lưu giá (BD-08), nên giá đổi không làm đổi phiên bản giỏ. Phường/xã bắt buộc: từ 01/07/2025 địa chỉ hành chính còn hai cấp; `district` vẫn nhận cho địa chỉ cũ.

Đặt đơn bỏ đúng số đã đặt khỏi giỏ **trong cùng transaction**, cho cả COD lẫn thẻ ([ADR-0016](adr/0016-cart-leaves-at-order.md)): response về là giỏ đã đúng.

```json
201 Created
Location: /api/v1/checkout/orders/SS-2026-000123
Set-Cookie: order_access=…; Path=/api/v1/checkout/orders; Max-Age=3600; HttpOnly; SameSite=Lax
{ "data": {
  "orderNumber": "SS-2026-000123",
  "status": "PENDING_PAYMENT",
  "total": { "amount": 2830000, "currency": "VND" },
  "reservationExpiresAt": "2026-12-10T14:15:00Z"
} }
```

Body bọc `{ "data": … }` như mọi API; `Idempotency-Key` từ ORD-04. COD trả `status: "CONFIRMED_COD"`, `reservationExpiresAt: null` (hàng trừ ngay, M3 plan D-12) và trừ hàng đã đặt khỏi giỏ; thẻ trả `PENDING_PAYMENT`, giữ hàng 15 phút, giỏ còn nguyên tới khi trả tiền (D-6).

Đặt đơn **không gọi Stripe**: transaction đặt đơn chỉ ghi DB, để chờ cổng thanh toán không giữ khóa tồn kho ([G4.06](file:///D:/LearningSE/Lessons/gd4-backend/06-transaction.md)). Hệ quả: response đặt đơn (được lưu nguyên văn để replay idempotency) không chứa `clientSecret`.

**Bắt đầu thanh toán thẻ** (ORD-05): `POST /api/v1/checkout/orders/{orderNumber}/payment`, không body, gửi kèm cookie `order_access` → `200 { "data": { "provider": "STRIPE" | "FAKE", "clientSecret": "…" } }`, `Cache-Control: no-store`.

- Thanh toán (`payment.payment` `AWAITING`) đã có từ lúc đặt đơn ([ADR-0012](adr/0012-payment-module.md)). Lần đầu gọi: module payment tạo một lần thử, tức một PaymentIntent cho tổng tiền (idempotency key của Stripe = `<paymentId>-<position>`), và ghi dòng `payment_attempt` `OPEN`. Các lần sau (tải lại trang, hai tab): còn lần thử mở thì đọc lại đúng PaymentIntent đó. Lần thử trước đã bị hủy (job chốt tiền, đặt lại từ giỏ thất bại) thì tạo lần thử mới ở vị trí kế tiếp. Hai request song song cùng ra một PaymentIntent (cùng idempotency key); `uk_payment_attempt_position` giữ một dòng. `clientSecret` không bao giờ lưu ở server.
- Không có `STRIPE_SECRET_KEY` → `provider: "FAKE"` (M3 plan D-4): `clientSecret` giả, Stripe.js không dùng được.
- 404 `ORDER_NOT_FOUND`: như trang xác nhận (thiếu/sai cookie, quá 1 giờ…). 409 `ORDER_NOT_PAYABLE`: đơn COD hoặc không còn `PENDING_PAYMENT`. 409 `PAYMENT_CLOSED`: đơn vừa hết hạn hoặc bị thay trong lúc tạo lần thử (lần thử vừa tạo bị hủy ở cổng). 503 `PAYMENT_PROVIDER_UNAVAILABLE`: Stripe lỗi hoặc quá thời gian (3 s kết nối, 8 s đọc, thử lại 1 lần: chậm nhất khoảng 22,5 s, PAY-01); đơn và lượt giữ hàng vẫn nguyên, gọi lại được. Không ai trả thì job hết hạn (ORD-07) dọn đơn như mọi đơn thẻ.

Response đặt đơn:

- Đơn của khách vãng lai: response đặt cookie `order_access` (HttpOnly, `SameSite=Lax`, `Path=/api/v1/checkout/orders`, 1 giờ). Đặt đơn khác ghi đè cookie: chỉ đơn mới nhất xem được.
- `Location: /api/v1/checkout/orders/{orderNumber}` (không trỏ `/orders/…`, đó là API của member).

**Trang xác nhận**: `GET /api/v1/checkout/orders/{orderNumber}` gửi kèm cookie trên → `200 { "data": { orderNumber, status, paymentMethod, placedAt, email, shippingAddress, lines[] (skuId, productName, colorName, sizeLabel, imageUrl, unitPrice, quantity, lineTotal), subtotal, discount, shippingFee, total } }`, `Cache-Control: no-store`. Không có cookie, cookie của đơn khác, quá 1 giờ sau khi đặt, mã sai định dạng hay không có đơn đều là **cùng một** 404 `ORDER_NOT_FOUND`, để không dò được mã đơn nào có thật. Tra cứu bằng mã + email là FR-ORD-05 (⏳ M6).

Lỗi của `POST /checkout/orders`:

- 400 `VALIDATION_FAILED`: thiếu trường, email sai, số điện thoại không phải số Việt Nam 10–11 chữ số, trường dài quá 100 ký tự, `paymentMethod` không phải `CARD`/`COD`, thiếu `expectedTotal` hoặc `amount` âm, `currency` không phải mã ISO 4217, thiếu `expectedCartVersion` hoặc âm, thiếu phường/xã.
- 409 `CART_EMPTY`, `CART_ITEM_UNAVAILABLE` (kèm `skuIds`) như `/checkout/quote`.
- 409 `INSUFFICIENT_STOCK`: không SKU nào được giữ, không đơn nào được tạo (FR-CHK-03); body liệt kê mọi dòng thiếu:

```json
{ "type": "https://strideshop.dev/errors/insufficient-stock", "title": "Insufficient stock",
  "status": 409, "code": "INSUFFICIENT_STOCK",
  "shortages": [ { "skuId": "…", "requested": 2, "available": 1 } ] }
```

- Một giỏ chỉ có một đơn chờ trả tiền (BD-09, ORD-07): đặt lại từ cùng giỏ thì đơn `PENDING_PAYMENT` cũ bị hủy (lần thử của nó hủy ở Stripe, thanh toán `CLOSED`, hàng được nhả) rồi mới giữ hàng cho đơn mới.
- 409 `PRICE_CHANGED` (BD-12, ORD-11): tổng server vừa tính khác `expectedTotal` (giá, khuyến mãi hay phí giao hàng đã đổi). Không đặt đơn, không giữ hàng. Body có cả hai con số: `{ …, "code": "PRICE_CHANGED", "expectedTotal": { "amount": 1830000, "currency": "VND" }, "total": { "amount": 1930000, "currency": "VND" } }`. Client tải lại `/checkout/quote` cho khách xem, khách đặt lại với tổng mới (body khác nên `Idempotency-Key` cũng mới).
- 409 `CART_CHANGED` (REV-07, U-1): giỏ không còn ở `expectedCartVersion`: tab khác vừa thêm, xóa, đổi size, hoặc vừa đặt chính giỏ này (khóa lạc quan của giỏ trong transaction đặt đơn). Không đặt đơn, không giữ hàng. Client tải lại `/checkout/quote`, khách xem rồi bấm lại (body mới nên `Idempotency-Key` cũng mới). Hai tab không bao giờ ra hai đơn từ một giỏ.

**Webhook Stripe** (ORD-06): `POST /api/v1/webhooks/stripe`, Stripe gọi, body là JSON sự kiện **nguyên văn** (chữ ký tính trên đúng chuỗi đó), header `Stripe-Signature: t=…,v1=…` ký bằng `STRIPE_WEBHOOK_SECRET`. Local: `stripe listen --forward-to localhost:8080/api/v1/webhooks/stripe` rồi chép secret nó in ra vào `backend/.env`.

| Tình huống | Trả về | Tác dụng |
|---|---|---|
| Chữ ký sai, thiếu header, ký quá 5 phút trước, chưa cấu hình secret | 400 `INVALID_WEBHOOK_SIGNATURE` | Không đụng DB |
| `payment_intent.succeeded`, đơn `PENDING_PAYMENT` | 200, body rỗng | Lần thử `SUCCEEDED`, `Payment` `PAID`; cùng transaction (`PaymentSucceededEvent`, ADR-0012) đơn `PAID`, trừ kho; sau commit trừ hàng đã đặt khỏi giỏ + xác nhận đơn |
| Cùng sự kiện gửi lại / gửi đồng thời; đơn đã `PAID` | 200 | Không đổi gì (dedupe `payment.processed_provider_event`, FR-CHK-08) |
| `succeeded` cho thanh toán đã `CLOSED` (đơn `EXPIRED`/`CANCELLED`), hoặc cho lần thử thứ hai khi đã có lần thử trả rồi | 200 | Ghi nợ hoàn vào `payment.late_refund` cùng transaction (REV-08), rồi hoàn toàn bộ lần thử đó qua Stripe; Stripe báo xong thì lần thử `REFUNDED` và xóa nợ, còn chờ thì job hoàn tiền hỏi lại sau. Thanh toán và đơn giữ nguyên (BD-11, ADR-0010) |
| `payment_intent.payment_failed` | 200 | Chỉ ghi log mã lỗi; khách thử lại trên cùng PaymentIntent (BD-14) |
| Sự kiện loại khác | 200 | Bỏ qua |
| Chưa thấy lần thử (PaymentIntent) trong DB | 500 | Không ghi gì; Stripe gửi lại (tới 3 ngày) |
| Stripe lỗi lúc hoàn tiền cho tiền tới muộn | 503 | Nợ hoàn đã ghi ở `late_refund`: Stripe gửi lại thì không làm lại, job hoàn tiền thử tiếp kể cả khi Stripe đã thôi gửi (REV-08) |

**Thuật toán Idempotency**
1. Tính `hash(body)`. Tìm `Idempotency-Key`.
2. Chưa có → `INSERT … ON CONFLICT DO NOTHING` (khóa chỗ), xử lý, lưu response.
3. Có, cùng hash, đã có response → trả lại response cũ.
4. Có, cùng hash, đang xử lý → 409 `REQUEST_IN_PROGRESS` (client retry sau).
5. Có, khác hash → 422 `IDEMPOTENCY_KEY_REUSED`.
6. Xóa key cũ hơn 24 h bằng job.

Bản đang chạy (ORD-04, `common/web/idempotency/IdempotencyFilter`): module có endpoint tự đăng ký theo URL, ví dụ `ordering/infrastructure/config/CheckoutIdempotencyConfig` (`POST /api/v1/checkout/orders`) và `inventory/infrastructure/config/StockAdjustmentIdempotencyConfig` (`POST /api/v1/admin/skus/*`). Thiếu key hoặc key không phải UUID → 400 `IDEMPOTENCY_KEY_REQUIRED`. Khóa là (`Idempotency-Key`, method + path), hash là SHA-256 của body. Câu giành khóa tự commit ngay, ngoài transaction đặt đơn, để request trùng chạy song song thấy khóa liền. Riêng đặt đơn thành công, câu trả lời được lưu **trong** transaction đặt đơn (EVT-01, `IdempotentResponseRecorder`): app chết ngay sau commit thì gửi lại vẫn nhận đúng mã đơn. Khóa đã có câu trả lời thì không gì ghi đè hay xóa nó nữa. Response 2xx **và 4xx** được lưu và trả lại nguyên văn (status, `Content-Type`, `Location`, `Set-Cookie` từ ORD-05, body) kèm header `Idempotent-Replayed: true`; 5xx hoặc exception thì xóa khóa để gửi lại được xử lý lại. Vì 4xx cũng được lưu và body không chứa giỏ, client phải **sinh key mới** sau khi sửa giỏ (ví dụ sau `INSUFFICIENT_STOCK`); frontend làm việc này bằng `cartRevision` (REV-03). Với các response còn lại (4xx, chỉnh kho), không lưu được (DB lỗi đúng lúc đó) thì client vẫn nhận response thật, khóa ở lại `IN_PROGRESS` và lần gửi lại trong 2 phút nhận 409. Khóa `IN_PROGRESS` quá **2 phút** (app chết giữa chừng; đặt đơn xong trong vài giây) thì lần gửi lại lấy khóa và xử lý lại (REV-08), không phải chờ 24 giờ. Key cũ hơn 24 giờ bị xóa khi có request mới cùng key; job dọn định kỳ ở ORD-07.

### 4.4. Auth & Account

| Method | Path | Mô tả |
|---|---|---|
| POST | `/auth/register` | Đăng ký |
| POST | `/auth/login` | Trả access token; set cookie refresh |
| POST | `/auth/refresh` | Xoay vòng refresh token |
| POST | `/auth/logout` | Thu hồi refresh token |
| POST | `/auth/password/forgot` | Gửi mail (luôn trả 202 dù email không tồn tại — chống dò tài khoản) |
| POST | `/auth/password/reset` | Đặt lại bằng token |
| GET | `/me` | Tài khoản đang đăng nhập |
| GET / POST / PUT / DELETE | `/me/addresses[/{id}]` | Sổ địa chỉ |
| GET | `/me/wishlist` | Danh sách của chủ access token, `data.colorwayCodes` mới lưu trước, kể cả mã ngừng bán. `Cache-Control: no-store` |
| PUT / DELETE | `/me/wishlist/{colorwayCode}` | Thêm hoặc bỏ, gọi lặp đều trả 204. Thêm mới mã chưa công khai trả 404. Có thể bỏ cả mã đã ngừng bán |
| POST | `/me/wishlist/merge` | Gộp `{"colorwayCodes":["AERO1","AERO2"]}` (1–100 mã, mỗi mã khớp `[A-Z0-9]{4,12}`) vào tài khoản, trả 204. Bỏ mã trùng, mã lạ và sản phẩm chưa phát hành. Giữ mã đã ngừng bán |
| POST | `/products/{productSlug}/reviews` | ⏳ M6b: viết đánh giá |

**Sổ địa chỉ** (CUS-01, FR-ACC-05): cần đăng nhập, chủ sổ lấy từ access token. Mọi API trả **cả sổ** `{ "data": { "addresses": [ { "id", "fullName", "phone", "line1", "line2", "ward", "district", "province", "isDefault" } ], "maxAddresses": 10 } }`, địa chỉ mặc định đứng đầu, sau đó theo thứ tự thêm; `Cache-Control: no-store`.

| API | Thành công | Lỗi |
|---|---|---|
| `GET /me/addresses` | 200; chưa lưu gì thì `addresses: []` | 401 |
| `POST /me/addresses` `{ fullName, phone, line1, line2?, ward, district?, province, makeDefault? }` | 201. Địa chỉ đầu tiên luôn thành mặc định | 400 `VALIDATION_FAILED` (luật như `shippingAddress` khi đặt đơn); 409 `ADDRESS_BOOK_FULL` (đã 10) |
| `PUT /me/addresses/{id}` (body như trên) | 200. `makeDefault: true` đặt làm mặc định; `false` trên địa chỉ đang mặc định **không** bỏ được mặc định | 400; 404 `ADDRESS_NOT_FOUND` (không có, hoặc của người khác) |
| `DELETE /me/addresses/{id}` | 200. Xoá địa chỉ mặc định thì địa chỉ cũ nhất còn lại thành mặc định | 404 `ADDRESS_NOT_FOUND` |

Số điện thoại lưu ở dạng đã chuẩn hoá (`+84 90…` → `090…`). Đặt đơn vẫn gửi `shippingAddress` đầy đủ: đơn chép địa chỉ lúc đặt, sửa sổ sau đó không đổi đơn cũ.

Đã làm (AUTH-01):

**`POST /auth/register`** `{ "email": "an@example.com", "password": "…" }` → `201 { "data": { "id", "email", "role": "CUSTOMER" } }`, `Cache-Control: no-store`. Đăng ký xong **chưa** đăng nhập.

- Email chuẩn hóa về chữ thường, bỏ khoảng trắng hai đầu. Email chưa được xác thực (M7).
- Mật khẩu: ít nhất 8 ký tự, nhiều nhất 72 byte UTF-8 (giới hạn của BCrypt; từ chối thay vì âm thầm cắt), chuẩn hóa Unicode NFKC, không cắt khoảng trắng, không bắt chữ hoa hay ký tự đặc biệt.
- `role` trong body bị bỏ qua: API này chỉ tạo `CUSTOMER`.

| Lỗi | Khi nào |
|---|---|
| 400 `VALIDATION_FAILED` | Email sai dạng (`emailValid`), mật khẩu quá ngắn hoặc quá dài (`passwordValid`), để trống (`email`, `password`). Response và log không bao giờ chứa giá trị mật khẩu |
| 400 `PASSWORD_TOO_COMMON` | Mật khẩu nằm trong `resources/identity/common-passwords.txt`, không phân biệt hoa thường |
| 409 `EMAIL_TAKEN` | Email đã có tài khoản (M4 plan D-13), kể cả khi hai request tới cùng lúc |

**Đăng nhập và phiên** (AUTH-02, [08 §1](08-security.md#1-xác-thực-authentication)):

| API | Thành công | Lỗi |
|---|---|---|
| `POST /auth/login` `{ email, password }` | 200 `{ "data": { "accessToken", "expiresIn": 900, "account": { "id", "email", "role" } } }` + cookie `refresh_token`, `signed_in` | 401 `INVALID_CREDENTIALS`, giống hệt nhau cho sai email và sai mật khẩu; 400 `VALIDATION_FAILED` |
| `POST /auth/refresh` (cookie, không body) | Như login: **cả hai token đều mới** | 409 `REFRESH_RACED`: tab khác vừa đổi, gọi lại ngay là được, **đừng** coi là đăng xuất. 401 `SESSION_ENDED`: phải đăng nhập lại, cookie bị xóa. 403 `ORIGIN_NOT_ALLOWED` |
| `POST /auth/logout` (cookie) | 204, cookie bị xóa; chưa đăng nhập cũng 204 | 403 `ORIGIN_NOT_ALLOWED` |
| `GET /me` | 200 `{ "data": { "id", "email", "role" } }` | 401 `UNAUTHENTICATED` |

- Gọi API cần đăng nhập: header `Authorization: Bearer <accessToken>`.
- Client nhận 401 `UNAUTHENTICATED` ở bất kỳ API nào (kể cả API công khai khi có gửi token) thì gọi `/auth/refresh` **một lần** rồi gửi lại.
- Refresh token không bao giờ nằm trong body: chỉ trong cookie `HttpOnly`, `SameSite=Strict`, `Path=/api/v1/auth`, 7 ngày.
- Cookie `signed_in=1` (WEB-12) đi cùng: đặt, gia hạn và xóa cùng lúc với `refresh_token`, nhưng `Path=/` và JavaScript đọc được. Web dùng nó để biết có nên gọi `/auth/refresh` không. Không API nào đọc nó.

**Quên mật khẩu** (AUTH-03, FR-ACC-04, [08 §1](08-security.md#1-xác-thực-authentication)):

| API | Thành công | Lỗi |
|---|---|---|
| `POST /auth/password/forgot` `{ email }` | 202, không có body, `Cache-Control: no-store`. **Luôn** 202, email có tài khoản hay không; có thì email chứa link `<WEB_BASE_URL>/reset-password#token=<token>` được gửi sau, trên thread khác | 400 `VALIDATION_FAILED` (email sai dạng) |
| `POST /auth/password/reset` `{ token, password }` | 204, xóa cookie `refresh_token` và `signed_in` của trình duyệt này. Mật khẩu đã đổi, **mọi phiên** của tài khoản đã kết thúc, **không** đăng nhập luôn | 400 `RESET_TOKEN_INVALID`: link không có, đã dùng, hết hạn hoặc đã có link mới hơn (một mã cho mọi lý do). 400 `PASSWORD_TOO_COMMON`, `VALIDATION_FAILED` (luật mật khẩu như đăng ký); hai lỗi này **không** làm hỏng link |

- Link dùng **một lần**, trong **30 phút**. Mỗi tài khoản chỉ có một link: xin lại thì link trong email trước hết tác dụng.
- Token nằm sau `#` nên trình duyệt không gửi nó lên server nào, nó không vào log truy cập hay header `Referer`. Trang web đọc nó rồi gửi trong body của `/password/reset`.
- Địa chỉ trong link lấy từ cấu hình `strideshop.auth.password-reset.link-base` (`WEB_BASE_URL`), **không** từ header `Host`/`X-Forwarded-Host` của request.
- Access token đã cấp trước khi đổi vẫn dùng được tới khi hết hạn, tối đa 15 phút (như đăng xuất, ADR-0003).

### 4.5. Admin (`/api/v1/admin/**`, role `ADMIN` hoặc `STAFF`)

| Method | Path | Role |
|---|---|---|
| GET, POST | `/admin/categories` | ADMIN (ADM-01) |
| PUT | `/admin/categories/{id}` | ADMIN — tên, thứ tự, ẩn/hiện |
| GET | `/admin/products?q=&status=&page=&pageSize=` | ADMIN — sửa gần nhất trước |
| POST | `/admin/products` | ADMIN — tạo bản nháp |
| GET, PUT | `/admin/products/{id}` | ADMIN |
| GET | `/admin/products/{id}/last-edit` | ADMIN — ai sửa gần nhất, lúc nào (WEB-15) |
| GET | `/admin/products/{id}/stock` | ADMIN — tồn kho từng SKU, gồm SKU ẩn (WEB-15) |
| POST | `/admin/products/{id}/publish`, `/admin/products/{id}/archive` | ADMIN |
| POST | `/admin/products/{id}/colorways` | ADMIN |
| PUT | `/admin/colorways/{id}` | ADMIN — màu, giá, badge, ẩn/hiện |
| POST | `/admin/colorways/{id}/skus` | ADMIN — thêm size, tồn kho bắt đầu ở 0 |
| PUT | `/admin/skus/{id}` | ADMIN — ẩn/hiện |
| POST | `/admin/media/presigned-upload` | ADMIN — xin địa chỉ tải ảnh thẳng lên kho (ADM-02) |
| PUT | `/admin/colorways/{id}/images` | ADMIN — thay cả danh sách ảnh của phối màu (ADM-02) |
| POST | `/admin/skus/{id}/stock-adjustments` | ADMIN — nhập hàng, chỉnh kho; **Idempotency-Key bắt buộc** (ADM-03) |
| GET | `/admin/orders?status=&from=&to=&q=&page=&pageSize=` | STAFF, ADMIN (ORD-10, REV-07) |
| GET | `/admin/orders/{orderNumber}` | STAFF, ADMIN (WEB-16) |
| POST | `/admin/orders/{orderNumber}/transitions` | STAFF, ADMIN — `{ "to": "SHIPPED", "trackingNo": "…" }`; hủy cần thêm `from`, `reason` (ORD-10, WEB-16) |
| CRUD | `/admin/promotions` | ⏳ M6b, ADMIN |
| GET | `/admin/reports/sales?from=&to=` | ⏳ M8, ADMIN |

Quản trị catalog (ADM-01):
- **Không có `DELETE`**: đơn cũ, giỏ, tồn kho còn trỏ tới SKU. Sản phẩm thì `archive` (bán lại bằng `publish`, giữ ngày phát hành đầu tiên); danh mục, phối màu, size có `hidden`. Thứ bị ẩn không còn ở PLP, PDP và không thêm vào giỏ hay đặt hàng được. Ẩn danh mục chỉ bỏ nó và các nhánh con khỏi menu, sản phẩm trong đó vẫn bán.
- **`version`**: mọi lần sửa sản phẩm, phối màu, size đều gửi `version` của **sản phẩm** đọc được gần nhất. Không khớp → 409 `CONCURRENT_MODIFICATION`, không lưu gì. Trả lời thành công là cả sản phẩm với `version` mới, dùng ngay cho lần sửa sau.
- Gặp 409 đó thì hỏi `GET /admin/products/{id}/last-edit` → `{ "email", "at" }` để nói ai vừa sửa. `email` là `null` khi chưa ai sửa từ lúc tạo. Chỉnh kho không tính là sửa sản phẩm.
- `PUT` thay toàn bộ các trường sửa được; thiếu `hidden` hay `promotionExcluded` → 400, không ngầm hiểu là `false`.
- `slug`, mã phối màu, nhãn size không đổi được sau khi tạo, vì URL, đơn hàng và mã SKU dựa vào chúng.
- `publish`: không có phối màu nào đủ ảnh và size → 409 `PRODUCT_NOT_PUBLISHABLE`; có phối màu đang hiện mà thiếu → 409 `COLORWAY_NOT_READY` (bổ sung hoặc ẩn nó). Phối màu thêm vào sản phẩm đang bán bắt đầu ở trạng thái ẩn.

Ảnh sản phẩm (ADM-02), ba bước:
1. `POST /admin/media/presigned-upload` body `{ "contentType": "image/webp", "sizeBytes": 81234 }` → `{ "uploadUrl", "contentType", "imageUrl", "expiresAt" }`. Chỉ JPEG, PNG, WebP (khác: 400 `INVALID_IMAGE`), tối đa 5 MB.
2. Trình duyệt `PUT` file vào `uploadUrl` kèm header `Content-Type` đúng như trên. Địa chỉ dùng được 10 phút; loại file hay số byte khác lúc xin thì kho từ chối (403).
3. `PUT /admin/colorways/{id}/images` body `{ "version": 7, "images": ["/media/products/….webp", …] }`: cả danh sách mới, đúng thứ tự, ảnh đầu là ảnh chính. Thêm, bỏ, đổi thứ tự đều là lệnh này.
   - 409 `IMAGE_NOT_UPLOADED`: chưa có file trong kho. 400 `INVALID_IMAGE`: nội dung không phải loại ảnh đã khai, địa chỉ không phải của kho, hoặc trùng. 400 `VALIDATION_FAILED`: quá 10 ảnh. 409 `COLORWAY_NOT_READY`: bỏ hết ảnh của phối màu đang bán.
- Kho không trả lời hoặc chưa cấu hình: 503 `IMAGE_STORAGE_UNAVAILABLE`.

Tồn kho (ADM-03): `POST /admin/skus/{id}/stock-adjustments` body `{ "reason": "RECEIVE" | "ADJUST", "delta": 50, "note": "Lô tháng 12" }` → `{ "skuId", "onHand", "reserved", "available" }` sau khi chỉnh.
- `delta` là **thay đổi**, không phải số tồn mới: trong lúc admin đếm hàng vẫn có người mua. `RECEIVE` chỉ tăng, `ADJUST` tăng hoặc giảm; sai thì 400 `INVALID_STOCK_ADJUSTMENT`.
- Bớt quá số chưa giữ cho khách → 409 `INSUFFICIENT_STOCK` kèm `shortages[0].available`, không đổi gì. Khách đang giữ hàng không bị ảnh hưởng.
- Gửi lại cùng `Idempotency-Key` thì nhận lại response cũ, kho không cộng hai lần. Bị 409 rồi muốn thử lại thì dùng key mới.
- Mỗi lần chỉnh là một dòng `inventory_movement`: ai (`actor`), khi nào, bao nhiêu, vì sao (`note`).

## 5. Ví dụ Controller (Spring Boot)

Trích [`CheckoutController`](../backend/src/main/java/com/strideshop/ordering/infrastructure/restapi/CheckoutController.java) (bỏ annotation OpenAPI). Controller chỉ làm ba việc: tìm ra người gọi là ai, đổi request thành command, đổi view thành response. `Idempotency-Key` do `IdempotencyFilter` lo trước khi tới đây (§4.3).

```java
@PostMapping("/orders")
public ResponseEntity<UIApiResponse<PlacedOrderResponse>> placeOrder(
        Principal caller,                                       // null = khách vãng lai
        @CookieValue(name = CookieValues.CART_ID, required = false) String cartId,
        @Valid @RequestBody PlaceOrderRequest request) {
    PlacedOrderView order =
            placeOrder.place(
                    request.toCommand(SignedInAccount.idOf(caller), cartOf(caller, cartId)));
    ResponseEntity.BodyBuilder created =
            ResponseEntity.created(URI.create("/api/v1/checkout/orders/" + order.orderNumber()))
                    .cacheControl(CacheControl.noStore());
    if (order.accessToken() != null) {                          // chỉ đơn của khách vãng lai
        created.header(HttpHeaders.SET_COOKIE, accessCookie.issue(order.accessToken()).toString());
    }
    return created.body(UIApiResponse.of(PlacedOrderResponse.from(order)));
}
```

## 6. Tài liệu & hợp đồng

- **springdoc-openapi** sinh `/v3/api-docs`. Swagger UI (`/swagger-ui.html`) chỉ bật ở profile `local`; nginx ở staging không chuyển cả hai đường ra internet.
- Frontend sinh TypeScript types từ `frontend/openapi.json` (`openapi-typescript`): không viết tay kiểu dữ liệu, lệch hợp đồng thì `pnpm typecheck` đỏ ([07 §5](07-frontend.md#5-gọi-api)).
- Thay đổi API phá vỡ tương thích phải ghi CHANGELOG; từ `1.0.0` thì thêm ADR và tăng version.
- Chưa có bước so OpenAPI cũ/mới (`openapi-diff`) trong CI. Web và API nằm cùng repo, gộp cùng PR nên chưa cần; cần khi có client thứ hai ([G5.04](file:///D:/LearningSE/Lessons/gd5-kiem-thu/04-e2e-contract-load.md)).
