# 02 — SRS: Đặc tả yêu cầu phần mềm

| | |
|---|---|
| **Trạng thái** | Đang dùng; trạng thái từng yêu cầu ở [§8](#8-ma-trận-truy-vết-mẫu), mốc sau `v0.6.0` ở cột Mốc |
| **Đọc trước** | [G2.03 Yêu cầu](file:///D:/LearningSE/Lessons/gd2-quy-trinh/03-yeu-cau.md), [G2.04 PRD/SRS](file:///D:/LearningSE/Lessons/gd2-quy-trinh/04-prd-srs.md) |
| **Nguồn** | [00 Vision](00-vision-scope.md), [01 Discovery](01-requirements-discovery.md) |

## 1. Quy ước

- Mã yêu cầu: `FR-<MODULE>-<số>` (chức năng), `NFR-<LOẠI>-<số>` (phi chức năng).
- Câu yêu cầu viết theo **mẫu EARS**:
  - *Ubiquitous*: "Hệ thống **phải** …"
  - *Event-driven*: "**Khi** <sự kiện>, hệ thống **phải** …"
  - *State-driven*: "**Trong khi** <trạng thái>, hệ thống **phải** …"
  - *Unwanted*: "**Nếu** <điều kiện xấu>, **thì** hệ thống **phải** …"
  - *Optional*: "**Ở nơi** <có tính năng>, hệ thống **phải** …"
- Acceptance criteria viết theo **Given – When – Then** để chuyển thẳng thành test.
- Cột **Mốc** khớp với [13-roadmap-backlog.md](13-roadmap-backlog.md).

## 2. Thuật ngữ (Ubiquitous Language)

| Thuật ngữ | Nghĩa | Ví dụ |
|---|---|---|
| **Product** (Model) | Một mẫu sản phẩm | "Mesa Classic Shoes" |
| **Colorway** (Article) | Một phiên bản màu của Product, có mã riêng, ảnh riêng, giá riêng | `TC3189` – Midnight Black / Arctic White |
| **SKU** (Variant) | Một Colorway ở một size cụ thể; đơn vị tồn kho và đơn vị mua | `TC3189-42` |
| **Category** | Nút trong cây danh mục | Men › Shoes › Running |
| **Attribute** | Thuộc tính để lọc | sport=running, width=wide |
| **List price** / **Sale price** | Giá gốc / giá đang bán | 110 / 66 |
| **Cart** (Bag) | Giỏ hàng | — |
| **Reservation** | Giữ tạm tồn kho trong thời gian thanh toán | 15 phút |
| **Order** | Đơn đã đặt | `SS-2026-000123` |
| **Member** | Khách có tài khoản StrideClub | — |
| **Drop** | Đợt mở bán giới hạn tại thời điểm định trước | — |

## 3. Tác nhân (Actors) và vai trò

| Actor | Vai trò hệ thống (RBAC) |
|---|---|
| Guest | `ANONYMOUS` |
| Member | `CUSTOMER` |
| Staff | `STAFF` |
| Admin | `ADMIN` |
| Payment Provider (Stripe) | Hệ thống ngoài, gọi webhook |
| Email Service | Hệ thống ngoài |

## 4. Use case tổng quan

```mermaid
flowchart LR
  Guest((Guest)) --> UC1[Duyệt / lọc / tìm sản phẩm]
  Guest --> UC2[Xem chi tiết sản phẩm]
  Guest --> UC3[Quản lý giỏ hàng]
  Guest --> UC4[Thanh toán - guest checkout]
  Guest --> UC5[Đăng ký / Đăng nhập]
  Member((Member)) --> UC1 & UC2 & UC3
  Member --> UC6[Thanh toán với địa chỉ đã lưu]
  Member --> UC7[Wishlist]
  Member --> UC8[Lịch sử / hủy đơn]
  Member --> UC9[Viết đánh giá]
  Admin((Admin)) --> UC10[Quản lý catalog & tồn kho]
  Admin --> UC11[Quản lý khuyến mãi]
  Staff((Staff)) --> UC12[Xử lý đơn hàng]
  Stripe((Stripe)) --> UC13[Webhook kết quả thanh toán]
```

---

## 5. Yêu cầu chức năng

### 5.1. Catalog (CAT)

| Mã | Yêu cầu | Ưu tiên | Mốc |
|---|---|---|---|
| FR-CAT-01 | Hệ thống phải tổ chức danh mục dạng cây nhiều cấp (Gender › Category › Sub-category). | Must | M1 |
| FR-CAT-02 | Hệ thống phải lưu Product gồm: tên, slug duy nhất, mô tả, brand/line (Heritage, Performance, Sportswear), danh mục, thuộc tính. | Must | M1 |
| FR-CAT-03 | Mỗi Product phải có ≥ 1 Colorway; mỗi Colorway có mã duy nhất, tên màu, ≥ 1 ảnh, list price, sale price (tùy chọn). | Must | M1 |
| FR-CAT-04 | Mỗi Colorway phải có ≥ 1 SKU theo size; mỗi SKU có tồn kho riêng. | Must | M1 |
| FR-CAT-05 | Khi tổng tồn kho khả dụng của mọi SKU trong Colorway = 0, hệ thống phải hiển thị "Sold out" và chặn thêm vào giỏ. | Must | M3 |
| FR-CAT-06 | Khi tồn kho khả dụng của Colorway dưới ngưỡng (còn hàng ở dưới 5 cỡ khách thấy, hoặc tổng dưới 10 đôi; `ColorwayStock.FEW_SIZES`, `FEW_PAIRS`), hệ thống phải hiển thị "Only a few sizes left". | Should | M6 (dời M4 → M6 ở M4 plan Q-1; domain `StockItem.level` đã có) |
| FR-CAT-07 | Hệ thống phải hiển thị badge (New, Best Seller, Award Winning…) do admin gán; badge "New" tự hết hạn sau 30 ngày kể từ `releasedAt`. | Should | M3 |
| FR-CAT-08 | Hệ thống phải hiển thị % giảm = `round((list - sale) / list × 100)` khi có sale price. | Must | M1 |
| FR-CAT-09 | Hệ thống phải trả danh sách sản phẩm liên quan (cùng category và line, khác product, tối đa 12). | Should | M6 |
| FR-CAT-10 | Sản phẩm có cờ `promotionExcluded` phải hiển thị thông báo và không bị áp mã giảm giá. | Could | M6b |

**Acceptance criteria — FR-CAT-05**

```gherkin
Scenario: Colorway hết toàn bộ size
  Given colorway "TC3189" có các SKU size 40, 41, 42 đều có available = 0
  When khách mở trang chi tiết "TC3189"
  Then trang hiển thị nhãn "Sold out"
  And nút "Add to Bag" bị vô hiệu hóa
  And API POST /cart/items với sku "TC3189-42" trả 409 OUT_OF_STOCK
```

### 5.2. Tìm kiếm và lọc (SRCH)

| Mã | Yêu cầu | Ưu tiên | Mốc |
|---|---|---|---|
| FR-SRCH-01 | Hệ thống phải liệt kê Colorway theo danh mục, có phân trang (mặc định 48/trang) và trả tổng số kết quả. | Must | M1 |
| FR-SRCH-02 | Hệ thống phải cho lọc theo: gender, category, size, color, price range, sport, line, on-sale. Các giá trị trong cùng 1 filter là OR, giữa các filter là AND. | Must | M1 |
| FR-SRCH-03 | Hệ thống phải cho sắp xếp: `price_asc`, `price_desc`, `newest`, `top_sellers`. | Must | M1 |
| FR-SRCH-04 | Trạng thái lọc/sắp xếp/trang phải phản ánh trên URL để chia sẻ và back/forward được. | Must | M2 |
| FR-SRCH-05 | Hệ thống phải tìm kiếm full-text theo tên, line, màu; chịu lỗi chính tả nhẹ. | Should | M6 |
| FR-SRCH-06 | Hệ thống phải trả số lượng kết quả cho mỗi giá trị filter (facet count). | Should | M6 |
| FR-SRCH-07 | Khi người dùng gõ ≥ 2 ký tự trong ô search, hệ thống phải gợi ý tối đa 8 kết quả trong < 200 ms. | Could | M6 |

```gherkin
Scenario: Lọc kết hợp size và màu
  Given catalog có Mesa Classic màu đen (size 42 còn hàng) và màu trắng (size 42 hết hàng)
  When khách lọc category=shoes&size=42&color=black,white
  Then kết quả chứa Mesa Classic màu đen
  And kết quả không chứa Mesa Classic màu trắng
```

> Quyết định: lọc theo size chỉ trả những Colorway **còn hàng** ở size đó (giống hành vi thật: lọc size là để mua).

### 5.3. Giỏ hàng (CART)

| Mã | Yêu cầu | Ưu tiên | Mốc |
|---|---|---|---|
| FR-CART-01 | Hệ thống phải cho thêm SKU vào giỏ với số lượng 1–5 mỗi SKU (giới hạn chống gom hàng). | Must | M2 |
| FR-CART-02 | Nếu khách chưa chọn size, thì hệ thống phải không cho thêm vào giỏ và yêu cầu chọn size. | Must | M2 |
| FR-CART-03 | Guest phải có giỏ hàng định danh bằng `cartId` (cookie HttpOnly, 30 ngày). | Must | M2 |
| FR-CART-04 | Khi guest đăng nhập, hệ thống phải gộp giỏ guest vào giỏ member (cộng số lượng, cắt theo giới hạn). | Should | M4 |
| FR-CART-05 | Khi xem giỏ, hệ thống phải tính lại giá và kiểm tra tồn kho hiện tại; dòng nào hết hàng/thiếu hàng phải được đánh dấu. *(DISC-02: dời M3 → M4; M3 chỉ đánh dấu dòng thiếu sau khi đặt hàng thất bại, WEB-10)* | Must | M4 |
| FR-CART-06 | Hệ thống phải hiển thị số lượng sản phẩm trong giỏ ở header (mini-cart). | Must | M2 |
| FR-CART-07 | Ở nơi có mã giảm giá, hệ thống phải cho áp 1 mã/đơn và hiển thị số tiền giảm. | Should | M6b |
| FR-CART-08 | Khách phải đổi được số lượng một dòng (1–5) và xóa dòng khỏi giỏ; giỏ hiển thị tên, ảnh, màu, size, đơn giá hiện tại và tạm tính. *(thêm ở DISC-01)* | Must | M2 |

### 5.4. Thanh toán (CHK)

| Mã | Yêu cầu | Ưu tiên | Mốc |
|---|---|---|---|
| FR-CHK-01 | Checkout gồm các bước: (1) email + địa chỉ giao hàng, (2) phương thức giao hàng, (3) chọn phương thức thanh toán, xem lại tóm tắt đơn và bấm **Đặt hàng**, (4) chỉ với thẻ: nhập thẻ (Stripe Payment Element). Xong thì khách tới trang xác nhận đơn. *(sửa ở DISC-02)* | Must | M3 |
| FR-CHK-02 | Khi khách bấm **Đặt hàng**, hệ thống phải **reserve** tồn kho cho mọi dòng trong giỏ; reserve là **tất cả hoặc không** (all-or-nothing). Đơn thẻ được giữ hàng ít nhất 15 phút để trả tiền; đơn COD trừ kho ngay khi đặt. *(sửa ở DISC-02)* | Must | M3 |
| FR-CHK-03 | Nếu một SKU không đủ hàng khi reserve, thì hệ thống phải không reserve SKU nào và trả danh sách SKU thiếu. | Must | M3 |
| FR-CHK-04 | Khi reservation hết hạn mà chưa thanh toán, hệ thống phải giải phóng tồn kho và chuyển đơn sang `EXPIRED`, nhưng chỉ sau khi chắc chắn tiền không thể về nữa (BD-10). | Must | M3 |
| FR-CHK-05 | API đặt hàng phải **idempotent** theo header `Idempotency-Key`: gửi lại cùng key trong 24 h trả về đúng đơn đã tạo, không tạo đơn mới. | Must | M3 |
| FR-CHK-06 | Hệ thống phải hỗ trợ thanh toán Stripe (test mode) và COD. | Must | M3 |
| FR-CHK-07 | Khi nhận webhook thanh toán thành công (đã xác thực chữ ký), hệ thống phải chuyển đơn sang `PAID`, trừ tồn kho thật (commit reservation) và gửi email xác nhận. Đơn COD nhận email xác nhận ngay khi đặt (BD-13). | Must | M3 |
| FR-CHK-08 | Webhook phải xử lý được việc nhận trùng sự kiện (at-least-once) mà không đổi trạng thái hai lần. | Must | M3 |
| FR-CHK-09 | Tổng tiền phải tính ở server: `subtotal − discount + shipping`; client không được gửi giá. | Must | M3 |
| FR-CHK-10 | Phí ship: miễn phí cho member hoặc đơn ≥ ngưỡng `FREE_SHIPPING_THRESHOLD`; còn lại phí cố định. | Should | M3 |

```gherkin
Scenario: Hai khách cùng mua đôi cuối cùng
  Given SKU "TC3189-42" có available = 1
  When khách A và khách B cùng lúc bắt đầu thanh toán với 1 đôi "TC3189-42"
  Then đúng 1 khách reserve thành công
  And khách còn lại nhận lỗi 409 INSUFFICIENT_STOCK với sku "TC3189-42"
  And available của "TC3189-42" = 0, reserved = 1

Scenario: Gửi lại request đặt hàng do mạng chập chờn
  Given khách đã gửi POST /checkout/orders với Idempotency-Key "abc-123" và nhận 201 order "SS-1"
  When khách gửi lại đúng request với Idempotency-Key "abc-123"
  Then hệ thống trả 201 với order "SS-1"
  And không có đơn mới nào được tạo
```

### 5.5. Đơn hàng (ORD)

| Mã | Yêu cầu | Ưu tiên | Mốc |
|---|---|---|---|
| FR-ORD-01 | Đơn hàng phải có mã dễ đọc dạng `SS-YYYY-NNNNNN`. | Must | M3 |
| FR-ORD-02 | Đơn phải lưu **ảnh chụp** (snapshot) tên, màu, size, giá tại thời điểm mua; đổi giá sản phẩm sau đó không ảnh hưởng đơn. | Must | M3 |
| FR-ORD-03 | Trạng thái đơn tuân theo state machine ở [03-domain-model.md](03-domain-model.md#4-state-machine-đơn-hàng); chuyển trạng thái không hợp lệ phải bị từ chối. | Must | M3 |
| FR-ORD-04 | Member phải xem được lịch sử đơn (mới nhất trước) và chi tiết từng đơn. | Must | M4 |
| FR-ORD-05 | Guest phải tra cứu được đơn bằng mã đơn + email; kết quả chỉ để xem và che bớt số điện thoại, địa chỉ (BD-15). *(M4 plan Q-1: dời M4 → M6, cùng email đơn hàng)* | Should | M6 (ORD-13) |
| FR-ORD-06 | Member phải hủy được đơn khi trạng thái là `PENDING_PAYMENT`, `PAID` hoặc `CONFIRMED_COD` (tức trước khi kho bắt đầu xử lý); khi hủy đơn `PAID` phải hoàn tiền; đơn đã trừ kho (`PAID`, `CONFIRMED_COD`) phải trả lại tồn kho. Guest hủy qua hỗ trợ (BD-15). *(DISC-02: "khách" → member)* | Must | M4 |
| FR-ORD-07 | Staff phải chuyển được đơn `PAID` hoặc `CONFIRMED_COD` `→ PROCESSING → SHIPPED → DELIVERED`. | Must | M4 |
| FR-ORD-08 | Khi trạng thái đơn đổi, hệ thống phải gửi email thông báo (bất đồng bộ). | Should | M6 |
| FR-ORD-09 | Staff phải hủy được đơn `PROCESSING` (không giao được, hàng lỗi) và đơn `SHIPPED` giao thất bại khi hàng đã về kho; hủy thì trả lại kho và hoàn tiền nếu đã thu (BD-16, BD-17). *(thêm ở DISC-02)* | Must | M4 |
| FR-ORD-10 | Member phải gửi được yêu cầu trả **cả đơn** trong 30 ngày sau `DELIVERED`; staff nhận hàng thì đơn `RETURNED` (hoàn tiền, trả kho), từ chối thì đơn về `DELIVERED` (BD-16). *(thêm ở DISC-02)* | Should | M6b |

### 5.6. Tài khoản (ACC)

| Mã | Yêu cầu | Ưu tiên | Mốc |
|---|---|---|---|
| FR-ACC-01 | Khách phải đăng ký bằng email + mật khẩu (≥ 8 ký tự, không nằm trong danh sách mật khẩu phổ biến). | Must | M4 |
| FR-ACC-02 | Hệ thống phải xác thực bằng access token ngắn hạn (15 phút) + refresh token xoay vòng (7 ngày) lưu cookie HttpOnly. | Must | M4 |
| FR-ACC-03 | Nếu đăng nhập sai 5 lần trong 15 phút, thì hệ thống phải khóa tạm tài khoản 15 phút. | Must | M7 |
| FR-ACC-04 | Hệ thống phải hỗ trợ quên mật khẩu qua link một lần, hết hạn sau 30 phút. | Must | M4 |
| FR-ACC-05 | Member phải quản lý được tối đa 10 địa chỉ, 1 địa chỉ mặc định. | Should | M4 |
| FR-ACC-06 | Hệ thống phải hỗ trợ đăng nhập Google (OAuth2/OIDC). | Could | M7 |
| FR-ACC-07 | Khi khách đăng ký bằng email, hệ thống phải gửi link xác thực dùng một lần; chưa xác thực thì vẫn mua hàng được. | Should | M7 |

### 5.7. Wishlist (WISH), Review (REV), Loyalty (LOY)

| Mã | Yêu cầu | Ưu tiên | Mốc |
|---|---|---|---|
| FR-WISH-01 | Member phải thêm/bỏ Colorway khỏi wishlist bằng một thao tác (toggle) từ card hoặc PDP. *(M4 plan Q-1: dời M4 → M6, làm cùng FR-WISH-02)* | Must | M6 |
| FR-WISH-02 | Guest bấm wishlist phải được lưu tạm ở local storage và đồng bộ khi đăng nhập. | Could | M6 |
| FR-REV-01 | Hệ thống phải hiển thị điểm trung bình và số review mỗi Product. | Must | M2 |
| FR-REV-02 | Chỉ member đã có đơn `DELIVERED` chứa product đó mới được viết review (1 review/product/member). | Should | M6b |
| FR-REV-03 | Review gồm điểm 1–5, tiêu đề, nội dung, đánh giá size (nhỏ / vừa / rộng). | Should | M6b |
| FR-REV-04 | Review phải được Staff duyệt trước khi hiển thị công khai. | Should | M6b |
| FR-LOY-01 | Khi đơn chuyển `DELIVERED`, hệ thống phải cộng điểm = `floor(tổng tiền × 10)` cho member. | Could | M8 |
| FR-LOY-02 | PDP phải hiển thị "Members earn N points". | Could | M8 |

### 5.8. Khuyến mãi (PROMO)

| Mã | Yêu cầu | Ưu tiên | Mốc |
|---|---|---|---|
| FR-PROMO-01 | Admin phải tạo được mã giảm giá: loại (% / số tiền cố định), giá trị, thời gian hiệu lực, số lần dùng tối đa, giá trị đơn tối thiểu, phạm vi (toàn shop / category). | Should | M6b |
| FR-PROMO-02 | Nếu mã hết hạn / hết lượt / không đủ điều kiện, thì hệ thống phải trả lý do cụ thể. | Should | M6b |
| FR-PROMO-03 | Số lần dùng mã phải được đếm chính xác dưới tải đồng thời (không vượt `maxUses`). | Should | M6b |

### 5.9. Admin (ADM)

| Mã | Yêu cầu | Ưu tiên | Mốc |
|---|---|---|---|
| FR-ADM-01 | Admin phải CRUD được Category, Product, Colorway, SKU, ảnh. | Must | M5 |
| FR-ADM-02 | Admin phải nhập/điều chỉnh tồn kho; mọi thay đổi ghi vào sổ `inventory_movement` (ai, khi nào, bao nhiêu, lý do). | Must | M5 |
| FR-ADM-03 | Admin phải import catalog từ file CSV (hàng loạt, có báo cáo dòng lỗi). | Could | M6b |
| FR-ADM-04 | Hệ thống phải ghi audit log cho mọi thao tác của Admin/Staff. | Should | M7 |
| FR-ADM-05 | Admin phải xem dashboard: doanh thu theo ngày, top 10 sản phẩm, đơn theo trạng thái. | Could | M8 |

### 5.10. Drop / Flash sale (DROP)

| Mã | Yêu cầu | Ưu tiên | Mốc |
|---|---|---|---|
| FR-DROP-01 | Admin phải lên lịch Drop cho một Colorway với thời điểm mở bán và giới hạn mỗi khách. | Could | M8 |
| FR-DROP-02 | Trước giờ mở bán, nút mua phải hiển thị đếm ngược; API mua phải từ chối. | Could | M8 |
| FR-DROP-03 | Trong khi Drop đang diễn ra, hệ thống phải đưa khách vào hàng đợi ảo và cấp lượt mua theo thứ tự (FIFO). | Could | M8 |
| FR-DROP-04 | Mỗi member chỉ được mua tối đa `limitPerCustomer` đôi trong 1 Drop. | Could | M8 |

Chi tiết thiết kế: [12-scaling-flash-sale.md](12-scaling-flash-sale.md).

### 5.11. AI (AI)

Lộ trình và nguyên tắc: [roadmap-m6b-m9](sprints/roadmap-m6b-m9.md#10-nguyên-tắc-chung-cho-phần-ai).

| Mã | Yêu cầu | Ưu tiên | Mốc |
|---|---|---|---|
| FR-AI-01 | Hệ thống phải tìm được sản phẩm theo nhu cầu mô tả bằng lời ("giày đi mưa không trơn"), kể cả khi tên sản phẩm không chứa các từ đó. | Should | AI-1 |
| FR-AI-02 | Khi câu tìm chứa điều kiện (giá, size, màu), hệ thống phải tách thành bộ lọc mà khách thấy và bỏ được. | Could | AI-1 |
| FR-AI-03 | Nếu mô hình AI lỗi, quá hạn hoặc hết ngân sách, thì hệ thống phải tự chuyển về tìm kiếm full-text. | Must | AI-1 |
| FR-AI-04 | Khi khách hỏi về chính sách, hệ thống phải trả lời kèm nguồn; nếu tài liệu không có, thì phải nói không biết. | Should | AI-1 |
| FR-AI-05 | Agent mua sắm phải tìm, so sánh sản phẩm theo nhu cầu, và đề xuất thêm vào giỏ. | Should | AI-2 |
| FR-AI-06 | Agent chăm sóc khách phải tra được đơn của chính member đang đăng nhập, kiểm điều kiện trả hàng và soạn yêu cầu trả. | Should | AI-2 |
| FR-AI-07 | Nếu agent muốn thay đổi dữ liệu, thì hệ thống chỉ được thực hiện sau khi người dùng xác nhận đúng nội dung thay đổi đó. Agent không được thanh toán, hoàn tiền hay sửa giá. | Must | AI-2 |
| FR-AI-08 | Khi khách yêu cầu hoặc agent không xử lý được, hệ thống phải chuyển cho Staff kèm tóm tắt hội thoại. | Should | AI-2 |
| FR-AI-09 | Admin phải hỏi được số liệu kinh doanh bằng lời; mỗi con số trong câu trả lời phải dẫn về truy vấn tạo ra nó. | Could | AI-3 |
| FR-AI-10 | Ở nơi sản phẩm có đủ số review tối thiểu, hệ thống phải hiển thị tóm tắt, mỗi ý dẫn về review gốc. | Could | AI-3 |
| FR-AI-11 | Admin phải tạo được bản nháp mô tả sản phẩm bằng AI; chỉ lưu sau khi admin duyệt. | Could | AI-3 |

---

## 6. Yêu cầu phi chức năng (NFR)

Mỗi NFR phải **đo được** (có số và cách đo).

| Mã | Loại | Yêu cầu | Cách đo |
|---|---|---|---|
| NFR-PERF-01 | Hiệu năng | API GET danh sách/chi tiết sản phẩm p95 < 300 ms ở 100 RPS | k6 + Prometheus histogram |
| NFR-PERF-02 | Hiệu năng | API đặt hàng p95 < 800 ms ở 20 RPS | k6, với cổng thanh toán giả; thời gian gọi Stripe test mode đo và báo riêng vì không do hệ thống kiểm soát *(DISC-02)* |
| NFR-PERF-03 | Hiệu năng | Trang PLP/PDP: LCP < 2.5 s, CLS < 0.1, INP < 200 ms (4G, mobile) | Lighthouse CI |
| NFR-SCAL-01 | Mở rộng | Backend stateless, scale ngang được bằng cách thêm instance | Chạy 2 instance sau load balancer, test pass |
| NFR-SCAL-02 | Mở rộng | Chịu 2.000 RPS lúc Drop với tỉ lệ lỗi < 1% (không tính 429 có chủ đích) | k6 |
| NFR-AVAIL-01 | Sẵn sàng | Availability ≥ 99.5% / 30 ngày (staging) | Uptime check |
| NFR-CONS-01 | Nhất quán | 0 oversell: tổng sold + reserved ≤ stock tại mọi thời điểm | Load test + truy vấn kiểm tra bất biến |
| NFR-SEC-01 | Bảo mật | Mật khẩu hash bằng BCrypt (cost ≥ 12) hoặc Argon2id | Code review, unit test |
| NFR-SEC-02 | Bảo mật | Không có lỗ hổng High/Critical trong dependency scan và SAST | CI (OWASP Dependency-Check / Trivy, CodeQL) |
| NFR-SEC-03 | Bảo mật | Mọi traffic qua HTTPS; cookie `Secure`, `HttpOnly`, `SameSite=Lax` | Kiểm tra header |
| NFR-SEC-04 | Bảo mật | Rate limit: login 10 req/phút/IP; API chung 100 req/phút/IP | Integration test |
| NFR-PRIV-01 | Riêng tư | Không lưu số thẻ; thanh toán qua trang/Elements của Stripe (PCI SAQ-A) | Review kiến trúc |
| NFR-A11Y-01 | Truy cập | Đạt WCAG 2.1 AA cho luồng mua hàng: dùng bàn phím được, có alt ảnh, contrast ≥ 4.5:1 | axe-core trong Playwright |
| NFR-SEO-01 | SEO | PLP/PDP render HTML ở server, có title/description/canonical/Open Graph, JSON-LD `Product` | Lighthouse SEO ≥ 95 |
| NFR-MAINT-01 | Bảo trì | Coverage dòng ≥ 80% ở domain + application; không có vòng phụ thuộc giữa module | JaCoCo, ArchUnit |
| NFR-OBS-01 | Quan sát | Mọi request có `traceId` trong log và response header `X-Request-Id` | Integration test |
| NFR-OPS-01 | Vận hành | Deploy không downtime; rollback ≤ 5 phút | Diễn tập |
| NFR-AI-01 | Chất lượng AI | Đổi prompt, mô hình hoặc retrieval không được làm điểm eval tụt quá ngưỡng (chốt ở RAG-08) | Eval trong CI và theo lịch |
| NFR-AI-02 | An toàn AI | 0 lần ghi dữ liệu không qua xác nhận, 0 lần lộ dữ liệu người dùng khác | Bộ red team (AGT-08) |
| NFR-AI-03 | Chi phí AI | Có trần chi phí mỗi ngày cho toàn hệ thống và mỗi phiên; chạm trần thì tắt tính năng AI, không tắt shop | Integration test, số đo token |
| NFR-AI-04 | Riêng tư AI | Không gửi họ tên, số điện thoại, địa chỉ cho mô hình; hội thoại tự xóa sau 30 ngày | Test lọc dữ liệu, review trace |

## 7. Quyết định nghiệp vụ

| ID | Quyết định | Lý do |
|---|---|---|
| BD-01 | Không giữ hàng khi ở giỏ; reserve 15 phút khi bắt đầu thanh toán | Giữ ở giỏ dễ bị "gom hàng"; adidas cũng không giữ hàng ở giỏ |
| BD-02 | Cho phép guest checkout, email bắt buộc | Giảm ma sát |
| BD-03 | Tối đa 5 đơn vị / SKU / giỏ | Chống đầu cơ |
| BD-04 | Giá sale và mã giảm giá cộng dồn, trừ sản phẩm loại trừ | Đơn giản, đúng thực tế |
| BD-05 | Một tiền tệ (VND hoặc USD, chọn 1), lưu tiền bằng số nguyên đơn vị nhỏ nhất | Tránh lỗi làm tròn số thực |
| BD-06 | Thêm lại SKU đã có trong giỏ thì **cộng dồn** số lượng; tổng vượt 5 → từ chối (409 `CART_LINE_LIMIT_EXCEEDED`), giỏ giữ nguyên. Số lượng gửi lên ngoài 1–5 là lỗi dữ liệu (400) | Một dòng mỗi SKU (domain `Cart`); vượt giới hạn là xung đột với trạng thái giỏ, không phải dữ liệu sai *(DISC-01)* |
| BD-07 | Giỏ guest chỉ được tạo khi thêm món đầu tiên; đọc giỏ khi chưa có cookie, cookie sai hoặc giỏ đã mất → giỏ rỗng, không lỗi | Không sinh giỏ rác cho mỗi lượt xem *(DISC-01)* |
| BD-08 | Giỏ không lưu giá: tên, ảnh, giá luôn lấy từ catalog lúc đọc (D-6). Sản phẩm bị gỡ (không còn publish) thì dòng đó vẫn còn để khách xóa; cảnh báo hết hàng/đổi giá là FR-CART-05 (M4, dời ở DISC-02) | Giá ở giỏ không bao giờ cũ *(DISC-01)* |
| BD-09 | ~~Mỗi giỏ có tối đa một đơn chờ thanh toán; đặt lại từ cùng giỏ thì đơn cũ bị thay (`SUPERSEDED`)~~ **Bỏ ở REV-07** ([ADR-0016](adr/0016-cart-leaves-at-order.md)): hàng rời giỏ ngay lúc đặt đơn, cho cả COD lẫn thẻ, nên không còn ai đặt lại từ cùng một giỏ. Đơn chưa trả mà kết thúc (`EXPIRED`, hoặc hủy từ `PENDING_PAYMENT`) thì hàng về lại giỏ, cùng transaction đóng đơn | Giỏ là "đang định mua", đơn là "đã chốt mua". Gỡ bốn mã lỗi, hai ràng buộc DB và một lần gọi cổng mỗi lần đặt lại *(DISC-02, REV-07)* |
| BD-10 | Hết 15 phút chỉ là **tới hạn**, chưa phải hết hạn. Job hết hạn hỏi cổng thanh toán trước: đã thu → xử lý như thanh toán thành công; đang xử lý → để lần chạy sau; còn lại → hủy PaymentIntent, hủy được mới nhả hàng và chuyển `EXPIRED`. Webhook thành công tới trước khi job chạy thì đơn vẫn `PAID` | Không bao giờ kết thúc đơn khi tiền còn có thể về *(DISC-02, [ADR-0010](adr/0010-late-payment.md))* |
| BD-11 | Tiền vẫn về cho đơn `EXPIRED`/`CANCELLED` (lưới an toàn; sau BD-10 gần như không xảy ra) → **tự động hoàn toàn bộ**, đơn giữ nguyên trạng thái, ghi cảnh báo. Không bán lại dù kho còn hàng | Khách có thể đã đặt đơn khác (BD-09) hoặc không còn muốn mua; một nhánh hiếm không đáng thêm `EXPIRED → PAID` *(DISC-02, ADR-0010)* |
| BD-12 | Đặt hàng gửi kèm **tổng tiền khách đã thấy** (`expectedTotal`); server vẫn tự tính (FR-CHK-09), khác tổng server → 409 `PRICE_CHANGED` kèm tổng cũ và tổng mới, không đặt đơn, không giữ hàng; web tải lại báo giá để khách xem rồi đặt lại (ORD-11). Làm ở M4, trước khi admin sửa được giá (M5); ở M3 giá chỉ đổi qua seed | Khách không bị tính khác con số vừa thấy mà không biết *(DISC-02)* |
| BD-13 | Email xác nhận: đơn COD gửi khi đặt thành công; đơn thẻ chỉ gửi khi `PAID`; đơn chờ thanh toán và đơn hết hạn không gửi. Gửi là phản ứng phụ (event sau commit, TD-10); M3 ghi log (M3 D-8), email thật từ NOTI-01 | Mail "đã nhận đơn" cho đơn chưa trả tiền dễ làm khách hiểu nhầm *(DISC-02)* |
| BD-14 | Thẻ bị từ chối: khách thử lại bao nhiêu lần cũng được trên **cùng PaymentIntent** tới khi đơn hết hạn; thanh toán lỗi không đổi trạng thái đơn. Muốn trả cách khác thì "Đổi cách thanh toán": đơn chưa trả bị hủy, hàng về giỏ, đặt lại (REV-07). Hết hạn thì hàng cũng tự về giỏ | Stripe cho thử lại trên một PaymentIntent và tự chặn gian lận *(DISC-02, REV-07)* |
| BD-15 | Đơn guest gắn với email, **không tự gắn** vào tài khoản đăng ký sau (email lúc checkout chưa được xác thực). Tra cứu bằng mã + email (FR-ORD-05) chỉ để xem, che bớt số điện thoại và địa chỉ; guest hủy đơn **đã trả hoặc COD** qua hỗ trợ. Ngoại lệ (REV-07): guest bỏ được đơn **chưa trả** bằng cookie `order_access` | Mã đơn + email dễ đoán được, không đủ để lộ thông tin cá nhân hay hủy đơn của người khác. `order_access` là token bí mật, và đơn chưa trả thì không có tiền phải hoàn *(DISC-02, REV-07)* |
| BD-16 | Hoàn tiền luôn là **toàn bộ** đơn, mỗi thanh toán hoàn tối đa một lần; trả hàng theo **cả đơn**. Thẻ hoàn tự động qua cổng thanh toán; COD (tiền mặt đã thu) hoàn thủ công ngoài hệ thống, staff đánh dấu đã hoàn. Hoàn một phần, trả một phần đơn: chưa làm | Mỗi đơn trực tuyến **một** `Payment`; khách có thể thử trả nhiều lần (`PaymentAttempt`, ví dụ lần thử trước hết hạn), nhưng tối đa một lần thử làm thanh toán `PAID` và chỉ lần đó được hoàn. Schema `payment` (V14, [ADR-0012](adr/0012-payment-module.md)) *(DISC-02)* |
| BD-17 | Một kho; không bán khi chưa có hàng (không đặt trước). Trả lại kho: hủy trước khi xuất kho → cộng ngay; giao thất bại hoặc trả hàng → cộng khi hàng về tới kho (staff xác nhận). Hàng trả về bị lỗi thì staff điều chỉnh sau (FR-ADM-02) | Tồn kho trên hệ thống khớp hàng trên kệ *(DISC-02)* |

## 8. Ma trận truy vết (mẫu)

Cập nhật khi làm. Có thể tự động hóa bằng cách gắn tag `@Tag("FR-CHK-02")` trong JUnit và grep.

**Mức** cho biết yêu cầu đã được hiện thực tới đâu: *Domain* = quy tắc nghiệp vụ có trong domain Java thuần và có test (M0); *Đầy đủ* = có thêm API/DB/UI theo mốc ghi ở §3. Một FR chỉ "xong" khi đạt *Đầy đủ*.

### 8.1. Đã có tới `v0.2.0` (M0 — Domain, M1 — Catalog & PLP)

| Yêu cầu | Story | Mức | Test | Code |
|---|---|---|---|---|
| FR-CAT-01 (cây danh mục) | CAT-01, CAT-02, CAT-03 | Đầy đủ (`GET /api/v1/categories/tree`) | `CategoryTest`, `CategoryQueryServiceTest`, `CategoryControllerTest`, `CategoryPersistenceAdapterIT`, `CategoryTreeIT` | `catalog/domain/model/Category.java`, `catalog/application/service/CategoryQueryService.java`, `catalog/infrastructure/restapi/CategoryController.java` |
| FR-CAT-02, FR-CAT-03, FR-CAT-04 | DOM-02, CAT-01, CAT-02 | Domain + lưu DB (API ở CAT-04) | `ProductTest`, `ColorwayTest`, `StringUtilsTest`, `CatalogSchemaIT`, `ProductPersistenceAdapterIT` | `catalog/domain/model/Product.java`, `Colorway.java`, `Sku.java`, `common/domain/util/StringUtils.java`; `db/migration/V1__catalog.sql`; `catalog/infrastructure/adapter/ProductPersistenceAdapter.java` |
| FR-CAT-07 (badge, "New" 30 ngày) | DOM-02, CAT-04 | Đầy đủ (PDP) | `ProductTest`, `ProductQueryServiceTest` | `catalog/domain/model/Product.java` (`badgesOf`, `isNew`), `catalog/application/service/ProductQueryService.java` |
| FR-CAT-08 (% giảm giá) | DOM-01, DOM-02, CAT-04 | Đầy đủ (PDP) | `MoneyTest`, `ColorwayTest`, `ProductQueryServiceTest` | `common/domain/model/Money.java` (`discountPercentFrom`), `catalog/domain/model/Colorway.java` |
| FR-CAT-02..04 qua API (PDP) | CAT-04 | Đầy đủ (`GET /api/v1/products/{colorwayCode}`) | `ProductQueryServiceTest`, `ProductControllerTest`, `ProductDetailIT` | `catalog/application/service/ProductQueryService.java`, `catalog/infrastructure/restapi/ProductController.java` |
| FR-SRCH-01, FR-SRCH-02, FR-SRCH-03 (PLP: phân trang, lọc kể cả size còn hàng, sắp xếp) | CAT-05, CAT-06 | Đầy đủ (`GET /api/v1/products`, chưa có facet — M6) | `ProductSearchCriteriaTest`, `ProductSearchQueryServiceTest`, `ProductSearchControllerTest`, `UIPageRequestInputTest`, `ProductSearchIT` | `search/application/service/ProductSearchQueryService.java`, `search/infrastructure/adapter/ProductListingJdbcAdapter.java`, `search/infrastructure/restapi/ProductSearchController.java` |
| NFR-PERF-01 (phần DB) | CAT-07 | Mức DB: p95 3,3–7,6 ms trên ~36.000 SKU (mức API: PERF-04) | `DevDataSeedServiceIT`; đo tay trong [perf/plp-query.md](perf/plp-query.md) | `devseed/application/service/DevDataSeedService.java`, `db/migration/V3__plp_indexes.sql` |
| FR-CAT-06, FR-CAT-09 | CAT-09 · Cảnh báo theo phối màu, gợi ý cùng dòng và danh mục | Đã triển khai | `ColorwayStockTest`, `GetAvailabilityServiceTest`, `ProductDetailIT`, `purchase-panel.test.tsx`, `size-availability.spec.ts` | `ColorwayStock`, `GetAvailabilityService`, `PurchasePanel`, `Related`, `getRail` |
| FR-CAT-06 (mức tồn kho) | DOM-03, CAT-09 | Domain | `ColorwayStockTest`, `ProductDetailIT` (cỡ ẩn không được tính) | `inventory/domain/service/ColorwayStock.java` |
| NFR-CONS-01 (0 oversell, bất biến trong bộ nhớ) | DOM-03, DOM-07 | Domain | `StockItemTest`, `ReservationTest` | `inventory/domain/model/StockItem.java`, `Reservation.java` |
| NFR-CONS-01 (0 oversell ở DB, đồng thời) | INV-01 | Mức DB (checkout ở M3) | `StockReservationConcurrencyIT`, `ReserveStockServiceTest` | `db/migration/V2__inventory.sql`, `inventory/application/service/ReserveStockService.java`, `inventory/infrastructure/adapter/StockReservationJdbcAdapter.java` |
| FR-ORD-01 | DOM-06 | Domain | `OrderNumberTest` | `ordering/domain/model/OrderNumber.java` |
| FR-CHK-01 (địa chỉ, email) | DOM-06 | Domain | `ShippingAddressTest`, `EmailTest` | `ordering/domain/model/ShippingAddress.java`, `common/domain/model/Email.java` |
| FR-ORD-02, FR-ORD-03, FR-ORD-06, FR-ORD-07, FR-CHK-06, FR-CHK-07 | DOM-04 | Domain | `OrderTest` | `ordering/domain/model/Order.java`, `OrderStatus.java`, `OrderLine.java` |
| FR-CHK-09, FR-CHK-10, FR-PROMO-01, FR-PROMO-02, FR-CAT-10 | DOM-05 | Domain | `PriceCalculatorTest`, `PromoCodeTest`, `M0CheckoutScenarioTest` | `pricing/domain/service/PriceCalculator.java`, `*Rule.java`, `model/PromoCode.java`; `ordering/domain/OrderCharges.java` |
| FR-CHK-02, FR-CHK-03, FR-CHK-04 | DOM-07 | Domain | `ReservationTest` | `inventory/domain/model/Reservation.java` |
| FR-CART-01, FR-CART-02, FR-CART-04 | DOM-08 | Domain | `CartTest` | `cart/domain/model/Cart.java`, `CartLine.java` |
| NFR-MAINT-01 | INF-03, QA-01 | Đầy đủ (cho domain) | `ArchitectureTest`, JaCoCo gate 80%, PIT gate 80% | `backend/pom.xml`, `.github/workflows/backend.yml` |
| NFR-OBS-01 (phần tối thiểu) | CAT-08 | `X-Request-Id` + log có `requestId` (JSON ở staging, INF-11); chưa có trace phân tán | `GlobalExceptionHandlerTest`, `StrideShopApplicationIT` | `common/web/RequestIdFilter.java` |

### 8.2. M2 — Frontend shop (`v0.3.0`)

Đường dẫn frontend tính từ `frontend/`.

| Yêu cầu | Story | Mức | Test | Code |
|---|---|---|---|---|
| FR-CAT-01 (menu danh mục) | WEB-02 | Đầy đủ (UI) | `mega-menu.test.tsx` | `features/catalog/components/{category-menu,mega-menu,mobile-menu}.tsx`, `api/catalog.server.ts` |
| FR-SRCH-01 (PLP phân trang, tổng số) | WEB-03 | Đầy đủ (UI) | `product-card.test.tsx`, `money.test.ts`, `pagination.test.ts`, `ProductSearchIT` (`hoverImageUrl`) | `features/search/components/{product-listing-view,product-card}.tsx`, `shared/components/price-tag.tsx`, `shared/lib/money.ts` |
| FR-SRCH-02, FR-SRCH-03 (lọc, sắp xếp trên UI) | WEB-04 | Đầy đủ (desktop; sheet mobile là phần co giãn) | `filters.test.ts` | `features/search/lib/filters.ts`, `components/{filter-panel,sort-select,applied-filters}.tsx` |
| FR-CART-01, FR-CART-03, FR-CART-06, FR-CART-08 (API giỏ guest, cookie, đếm, sửa/xóa) | CART-01 | Đầy đủ (API; UI ở CART-02) | `CartTest`, `CartServicesTest`, `CartControllerTest`, `CartPersistenceAdapterIT`, `CartIT` | `db/migration/V4__cart.sql`, `cart/application/service/*`, `cart/infrastructure/adapter/CartPersistenceAdapter.java`, `cart/infrastructure/restapi/CartController.java`, `CartCookie.java`; `catalog/application/port/driving/SkuSummaryQueryUseCase.java` |
| FR-CART-02 (bắt buộc chọn size) | WEB-05 | UI (nối API giỏ ở CART-02) | `size-selector.test.tsx`, `purchase-panel.test.tsx` | `features/catalog/components/{size-selector,purchase-panel}.tsx` |
| FR-CART-01, FR-CART-02, FR-CART-06, FR-CART-08 (Add to Bag optimistic, mini-cart, trang giỏ) | CART-02 | Đầy đủ (UI) | `use-cart.test.tsx`, `purchase-panel.test.tsx`; thử tay trên trình duyệt | `features/cart/hooks/use-cart.ts`, `components/{mini-cart,cart-contents,cart-line-item}.tsx` |
| FR-CAT-02..04, FR-CAT-06 trên UI (PDP: màu, size còn hàng) | WEB-05 | Đầy đủ | `size-selector.test.tsx`, `purchase-panel.test.tsx` | `features/catalog/components/{product-detail-view,product-gallery,color-swatches}.tsx`, `hooks/use-product-stock.ts` |
| NFR-SEO-01, NFR-PERF-03 | WEB-18 · HTTP 404 trước khi stream và Lighthouse CI | Kiểm tra Performance PLP/PDP, không thay số đo INP thực | `catalog-status.spec.ts`, Lighthouse CI | `frontend/src/proxy.ts`, `e2e/.lighthouserc.json` |
| FR-CHK-07, FR-SRCH-06, FR-SRCH-07 | REL-07 | [Đo staging](perf/m6-staging.md) | k6 và dừng backend sau commit | `load-tests/search.js` |
| NFR-SEO-01 (title, description, canonical, OG, JSON-LD `Product`, sitemap) | WEB-03, WEB-05, WEB-07 | Đầy đủ trừ `AggregateRating` (chưa có review); điểm Lighthouse SEO đo ở REL-03 | `product-structured-data.test.ts`, `structured-data.test.ts`; kiểm tra HTML `curl` | `features/catalog/lib/product-structured-data.ts`, `shared/lib/structured-data.ts`, `shared/components/{json-ld,breadcrumb}.tsx`, `app/sitemap.ts`, `app/robots.ts`, `catalog/lib/product-metadata.ts`, `search/lib/listing-metadata.ts` |
| FR-SRCH-04 (bộ lọc ↔ URL, back/forward) | WEB-04 | Đầy đủ | `filters.test.ts` (đi rồi về, dạng chuẩn, giá trị lạ); thử tay back/forward trên trình duyệt | `features/search/lib/{filters,listing-urls}.ts`, `components/{filter-context,filter-sheet}.tsx` (+ `filter-sheet.test.tsx`) |

### 8.3. M3 — Checkout & Order (`v0.4.0`)

| Yêu cầu | Story | Mức | Test | Code |
|---|---|---|---|---|
| FR-ORD-01, FR-ORD-02, FR-ORD-03, FR-CHK-09 (schema), FR-CHK-02..04 (bảng reservation) | ORD-01 | Mức DB | `OrderingSchemaIT`; đo index ở [perf/reservation-expiry.md](perf/reservation-expiry.md) | `db/migration/V5__ordering.sql`, `V6__inventory_reservation.sql` |
| FR-CHK-09, FR-CHK-10 (khách guest) | ORD-02 | Đầy đủ (member miễn phí ship ở M4) | `QuotePriceServiceTest`, `QuoteCheckoutServiceTest`, `CheckoutControllerTest`, `CheckoutQuoteIT` | `ordering/application/service/QuoteCheckoutService.java`, `pricing/application/service/QuotePriceService.java`, `pricing/infrastructure/config/PricingConfiguration.java` |
| FR-CHK-02, FR-CHK-03, NFR-CONS-01 (checkout), FR-ORD-01..03 (lưu đơn) | ORD-03 | Đầy đủ | `PlaceOrderServiceTest`, `PlaceOrderIT`, `CheckoutConcurrencyIT`, `OrderPersistenceAdapterIT`, `CommitReservationServiceTest`, `StockReservationConcurrencyIT` | `ordering/application/service/PlaceOrderService.java`, `ordering/infrastructure/adapter/OrderPersistenceAdapter.java`, `inventory/application/service/CommitReservationService.java`, `inventory/infrastructure/adapter/ReservationPersistenceAdapter.java` |
| FR-CHK-06 | ORD-05 Thanh toán thẻ Stripe (PaymentIntent); REV-01 tách khỏi transaction đặt đơn | Đầy đủ cùng WEB-11 (tạo PaymentIntent qua `POST /checkout/orders/{n}/payment`; `PAID` qua webhook ORD-06; nhập thẻ trên web ở WEB-11) | `StartCardPaymentServiceTest`, `StartPaymentAttemptServiceTest`, `StripePaymentProviderTest`, `FakePaymentProviderTest`, `PaymentConfigurationTest`, `PaymentTest`, `CheckoutControllerTest`, `PlaceOrderIT` | `ordering/application/service/StartCardPaymentService.java`, `payment/application/service/StartPaymentAttemptService.java`, `payment/infrastructure/adapter/{StripePaymentProvider,FakePaymentProvider,PaymentPersistenceAdapter}.java`, `payment/domain/model/Payment.java`, `db/migration/V8__card_payment.sql`, `V14__payment_module.sql` |
| FR-CAT-05 (chặn thêm SKU hết hàng) | CART-04 | Đầy đủ (API 409 `OUT_OF_STOCK`; PDP khóa nút từ WEB-05) | `CartServicesTest`, `CartIT`, `GlobalExceptionHandlerTest`, `use-cart.test.tsx` | `cart/application/service/AddCartItemService.java`, `cart/domain/exception/SkuOutOfStockException.java` |
| BD-05 (một tiền tệ), NFR không dùng thương hiệu thật | REV-01 | Đầy đủ (CHECK ở DB) | `CatalogSchemaIT`, `OrderingSchemaIT` | `db/migration/V9__single_currency.sql`, `V10__neutral_catalog_names.sql` |
| — (M3 plan D-10) | ORD-05 Trang xác nhận đơn của guest | Đầy đủ | `OrderGuestAccessTest`, `GetOrderServiceTest`, `OrderAccessTokensTest`, `CheckoutControllerTest`, `PlaceOrderIT`, `IdempotencyIT` | `ordering/application/service/GetOrderService.java`, `ordering/infrastructure/restapi/OrderAccessCookie.java` |
| FR-CHK-01, FR-CHK-05 (client) | WEB-10 Checkout bước 1–3 + COD | Đầy đủ cùng WEB-11 (bước 4 nhập thẻ + trang xác nhận) | `checkout-schema.test.ts`, `checkout-flow.test.tsx`, `use-place-order.test.tsx` (dòng thiếu sau đặt hàng: từ CART-03 do giỏ tự đánh dấu) | `frontend/src/features/ordering/components/checkout-flow.tsx`, `hooks/use-checkout.ts`, `lib/idempotency-key.ts`, `lib/checkout-schema.ts` |
| FR-CHK-01 (bước 4, xác nhận), FR-CHK-06 (web), BD-14 | WEB-11 Stripe Elements + trang xác nhận | Đầy đủ (chạy đầu-cuối với Stripe test mode, xem m3-plan) | `card-payment.test.tsx`, `order-confirmation.test.tsx`, `payment-step.test.tsx`, `use-place-order.test.tsx` | `frontend/src/features/ordering/components/{card-payment,order-confirmation,payment-step}.tsx`, `hooks/use-checkout.ts`, `lib/stripe.ts`, `frontend/src/app/(shop)/checkout/payment/[orderNumber]/page.tsx` |
| FR-CHK-07, FR-CHK-08, BD-11, BD-13, BD-14 | ORD-06 Webhook Stripe: chữ ký, dedupe, `PAID` + trừ kho, hoàn tiền về muộn; event sau commit (TD-10) | Đầy đủ (email: Một phần — ghi log, SMTP ở M6, D-8) | `StripeWebhookIT`, `StripeWebhookVerifierTest`, `PaymentRecorderTest`, `HandleProviderEventServiceTest`, `LatePaymentRefunderTest`, `PaymentTest`, `StripePaymentProviderTest`, `MarkOrderPaidServiceTest`, `PaymentEventsListenerTest`, `OrderConsumersTest`, `SendOrderConfirmationServiceTest`, `PlaceOrderServiceTest`, `PlaceOrderIT` | `payment/infrastructure/restapi/{StripeWebhookController,StripeWebhookVerifier}.java`, `payment/application/service/{PaymentRecorder,HandleProviderEventService,LatePaymentRefunder}.java`, `payment/infrastructure/adapter/ProcessedProviderEventJdbcAdapter.java`, `ordering/application/service/MarkOrderPaidService.java`, `ordering/infrastructure/event/{PaymentEventsListener,PurchasedItemsConsumer,OrderConfirmationConsumer}.java`, `common/messaging/event/SpringDomainEventPublisher.java`, `db/migration/V11__stripe_webhook.sql` |
| FR-CHK-04, BD-09, BD-10, FR-CHK-05 (dọn key 24 h) | ORD-07 Job hết hạn (hỏi cổng trước khi nhả, ShedLock) + đơn thay thế cùng giỏ + dọn `Idempotency-Key` | Đầy đủ | `ReservationExpiryIT`, `IdempotencyKeyCleanupJobIT`, `SettlePaymentServiceTest`, `ClosePaymentServiceTest`, `PendingOrderCloserTest`, `ExpireOverdueOrdersServiceTest`, `PlaceOrderServiceTest`, `PlaceOrderServiceTest`, `ReleaseReservationServiceTest`, `FindOverdueHoldsServiceTest`, `StripePaymentProviderTest`, `FakePaymentProviderTest`, `PaymentTest`; đo index ở [perf/superseded-order-lookup.md](perf/superseded-order-lookup.md), [perf/reservation-expiry.md](perf/reservation-expiry.md), [perf/idempotency-cleanup.md](perf/idempotency-cleanup.md) | `ordering/infrastructure/scheduler/ReservationExpiryJob.java`, `ordering/application/service/{ExpireOverdueOrdersService,PendingOrderCloser,PlaceOrderService}.java`, `payment/application/service/{SettlePaymentService,ClosePaymentService}.java`, `ordering/infrastructure/adapter/OrderPersistenceAdapter.java`, `inventory/application/service/{ReleaseReservationService,FindOverdueHoldsService}.java`, `inventory/infrastructure/adapter/{OverdueHoldsJdbcAdapter,StockReservationJdbcAdapter}.java`, `common/job/{SchedulingConfig,IdempotencyKeyCleanupJob}.java`, `db/migration/V12__reservation_expiry.sql` |
| BD-10, BD-11, BD-14, BD-16, NFR-MAINT-01 (không vòng phụ thuộc module) | ARCH-01 Bounded context + module `payment` ([ADR-0011](adr/0011-bounded-contexts.md), [ADR-0012](adr/0012-payment-module.md)) | Đầy đủ (API không đổi; mã lỗi mới `PAYMENT_CLOSED`, `PREVIOUS_ORDER_PAYMENT_PENDING`) | `ArchitectureTest`, `PaymentTest`, `OpenPaymentServiceTest`, `StartPaymentAttemptServiceTest`, `SettlePaymentServiceTest`, `ClosePaymentServiceTest`, `PaymentRecorderTest`, `PaymentProvidersTest`, `MarkOrderPaidServiceTest`, `PaymentSchemaIT`, `PaymentPersistenceAdapterIT`, `StripeWebhookIT`, `ReservationExpiryIT`, `GlobalExceptionHandlerTest`; đo index ở [perf/payment-lookup.md](perf/payment-lookup.md) | `payment/**`, `ordering/application/service/{PlaceOrderService,PendingOrderCloser,MarkOrderPaidService}.java`, `ordering/infrastructure/event/PaymentEventsListener.java`, `db/migration/V14__payment_module.sql` |
| BD-09, BD-10, NFR-CONS-01 (không oversell, không deadlock) | REV-02 Sửa sau deep review ORD-07 + ARCH-01 ([reviews](reviews/2026-12-12-ord07-arch01.md)) | Đầy đủ | `CheckoutConcurrencyIT` (8 tab một giỏ), `OrderingSchemaIT`, `ReservationExpiryIT`, `PlaceOrderServiceTest`, `CommitReservationServiceTest`, `LockStockServiceTest`, `DeferOverdueHoldServiceTest`, `ExpireOverdueOrdersServiceTest`, `ClosePaymentServiceTest`, `PendingOrderCloserTest`, `SettlePaymentServiceTest`, `StartPaymentAttemptServiceTest`, `PaymentRecorderTest`, `GlobalExceptionHandlerTest` | `db/migration/V12__reservation_expiry.sql`, `db/migration/V13__one_pending_order_per_cart.sql`, `ordering/infrastructure/adapter/OrderPersistenceAdapter.java`, `ordering/domain/exception/CheckoutInProgressException.java`, `inventory/application/service/{LockStockService,DeferOverdueHoldService,CommitReservationService}.java`, `ordering/application/service/{OrderPlacer,ExpireOverdueOrdersService,PendingOrderCloser}.java`, `payment/application/service/{ClosePaymentService,SettlePaymentService,StartPaymentAttemptService,PaymentRecorder}.java` |
| FR-CHK-02, FR-CHK-05, NFR-PERF-02 (đặt đơn khi đông người) | REV-03 Sửa sau khi đo tải ([reviews](reviews/2026-12-13-checkout-load.md)) | Đầy đủ; NFR-PERF-02: máy dev p95 59 ms ([perf/checkout.md](perf/checkout.md)), staging p95 127 ms (PERF-04) | `CheckoutConcurrencyIT` (50 đơn cùng lúc), `AsyncConfigTest`, `IdempotencyFilterTest`, `cart-revision.test.ts`, `use-cart.test.tsx`, `idempotency-key.test.ts`, `use-place-order.test.tsx`, `order-confirmation.test.tsx` | `common/config/AsyncConfig.java`, `common/messaging/outbox/OutboxRelay.java` (từ EVT-01), `common/web/idempotency/IdempotencyFilter.java`, `frontend/src/features/cart/lib/cart-revision.ts`, `frontend/src/features/ordering/lib/idempotency-key.ts` |
| FR-CHK-05 | ORD-04 Idempotent đặt hàng | Đầy đủ | `IdempotencyFilterTest`, `IdempotencyIT`, `GlobalExceptionHandlerTest` | `common/web/idempotency/IdempotencyFilter.java`, `IdempotencyStore.java`, `db/migration/V7__idempotency_key.sql` |

### 8.4. M4 — Tài khoản và đơn hàng của tôi (`v0.5.0`)

| Yêu cầu | Story | Mức | Test | Code |
|---|---|---|---|---|
| FR-SRCH-02, FR-CART-02, FR-CART-06, FR-CHK-01 (COD), FR-CAT-05 — kiểm đầu-cuối | QA-02 | Đầy đủ | `e2e/tests/guest-checkout.spec.ts` (E2E-01 bản COD), `size-availability.spec.ts` (E2E-02) | `e2e/playwright.config.ts`, `e2e/support/fixtures.sql`, `.github/workflows/e2e.yml` |
| FR-CART-04, FR-ACC-05, FR-CHK-07, FR-ORD-06 — kiểm đầu-cuối | QA-03 | Đầy đủ (thẻ qua cổng giả; nhập thẻ thật chạy tay, D-11) | `e2e/tests/member-journeys.spec.ts` (E2E-03, E2E-05), `card-payment.spec.ts` (E2E-04) | `e2e/support/payments.ts`, `e2e/scripts/start-backend.mjs` |
| FR-ORD-06, BD-11, BD-16 | ORD-09 Member hủy đơn, hoàn tiền ([ADR-0013](adr/0013-refund-on-cancel.md)) | API đầy đủ (`POST /orders/{n}/cancel`, `refundStatus` trong chi tiết đơn); nút hủy trên web ở WEB-14 | `OrderCancellationIT` (hủy hai lần cùng lúc, member đua với staff, 50 lượt hủy vượt cỡ pool, cổng lỗi lúc hủy), `OrderCancellerTest`, `CancelOrderServiceTest`, `PendingOrderCloserTest`, `RestockReservationServiceTest`, `ReservationTest`, `PaymentTest`, `RequestRefundServiceTest`, `RefundPaymentServiceTest`, `RetryPendingRefundsServiceTest`, `GetRefundStatusServiceTest`, `GetOrderServiceTest`, `FakePaymentProviderTest`, `PaymentSchemaIT`, `AccessControlIT`; đo index ở [perf/refund-retry.md](perf/refund-retry.md) | `ordering/application/service/{CancelOrderService,OrderCanceller,PendingOrderCloser,GetOrderService}.java`, `ordering/infrastructure/restapi/OrderController.java`, `inventory/application/service/RestockReservationService.java`, `inventory/infrastructure/adapter/StockReservationJdbcAdapter.java`, `payment/application/service/{RequestRefundService,RefundPaymentService,RetryPendingRefundsService,GetRefundStatusService}.java`, `payment/infrastructure/scheduler/RefundRetryJob.java`, `payment/infrastructure/adapter/PendingRefundsJdbcAdapter.java`, `db/migration/V19__order_cancellation.sql` |
| FR-ORD-07, FR-ORD-09, BD-17 | ORD-10 Staff xử lý đơn qua API | API đầy đủ (`GET /admin/orders`, `POST /admin/orders/{n}/transitions`), lịch sử đơn ghi người thực hiện; giao diện ở WEB-16 | `AdminOrderIT` (đi hết tới `DELIVERED`, hủy đơn đang đóng gói có hoàn tiền, hủy đơn giao thất bại, hai staff cùng lúc, lọc theo ngày giờ Việt Nam, member/guest bị chặn), `OrderTest`, `OrderCancellerTest`, `OrderAdvancerTest`, `TransitionOrderServiceTest`, `ListStaffOrdersServiceTest`, `OrderCancellationIT` (member không hủy được đơn đang xử lý), `AccessControlIT` | `ordering/application/service/{TransitionOrderService,OrderAdvancer,OrderCanceller,ListStaffOrdersService}.java`, `ordering/infrastructure/restapi/AdminOrderController.java`, `ordering/infrastructure/adapter/StaffOrderJdbcAdapter.java`, `db/migration/V20__order_status_changed_by.sql` |
| FR-ORD-04 (web) | WEB-13 Trang tài khoản và lịch sử đơn | Đầy đủ | `account-orders.test.tsx`, `account-gate.test.tsx`, `checkout-flow.test.tsx`, `date.test.ts`, `e2e/tests/account.spec.ts` | `frontend/src/proxy.ts`, `frontend/src/features/identity/components/account-gate.tsx`, `frontend/src/features/ordering/components/{order-history,account-order,order-details}.tsx`, `frontend/src/app/(shop)/account/` |
| FR-ORD-06 (web), BD-16 | WEB-14 Nút hủy đơn | Đầy đủ | `cancel-order.test.tsx` (hỏi lại, hủy COD, hủy đơn đã trả thì đang hoàn/đã hoàn, 409 vì nhân viên đã xử lý hay tab khác đã hủy, 503 tiền chưa rõ, khóa nút khi đang hủy) | `frontend/src/features/ordering/components/{cancel-order,account-order,order-details}.tsx`, `frontend/src/features/ordering/hooks/use-orders.ts`, `frontend/src/shared/ui/alert-dialog.tsx` |
| FR-ORD-04, FR-CHK-10 (member), BD-15 | ORD-08 Đơn của member | API đầy đủ; trang web ở WEB-13 | `CustomerOrdersIT`, `GetOrderServiceTest`, `PlaceOrderServiceTest`, `QuoteCheckoutServiceTest`, `OrderTest`, `AccessControlIT`, `e2e/tests/account.spec.ts` | `ordering/application/service/{OrderAccess,GetOrderService,ListCustomerOrdersService}.java`, `ordering/infrastructure/adapter/OrderHistoryJdbcAdapter.java`, `ordering/infrastructure/restapi/OrderController.java`, `db/migration/V18__customer_orders_index.sql` |
| FR-CART-04 | CART-05 Giỏ của member, gộp giỏ | Đầy đủ | `CartMergeIT`, `CartTest`, `CartServicesTest`, `CartPersistenceAdapterIT`, `PlaceOrderIT`, `merge-cart.test.ts`, `session.test.ts`, `e2e/tests/account.spec.ts` | `cart/application/service/{CartMerger,MergeCartService,CartFinder,RemovePurchasedItemsService}.java`, `frontend/src/features/cart/lib/merge-cart.ts`, `db/migration/V17__one_cart_per_customer.sql` |
| BD-12, BD-09 (COD), NFR-CONS-01 | ORD-11 Tổng tiền đã thấy, đơn trùng (M4 plan D-10, TD-18) | Đầy đủ (API, web) | `PlaceOrderServiceTest` (tổng khác: không đặt, không đụng đơn cũ hay kho), `OrderTest`, `QuoteCheckoutServiceTest`, `CartServicesTest`, `CheckoutControllerTest`, `OrderPersistenceAdapterIT` (cùng phiên bản giỏ → `CART_ALREADY_ORDERED`; đơn đã hủy thì đặt lại được), `CartPersistenceAdapterIT`, `PlaceOrderIT` (giá tăng sau khi xem tóm tắt), `CheckoutConcurrencyIT` (8 tab cùng đặt COD một giỏ → một đơn), `checkout-flow.test.tsx`, `use-place-order.test.tsx`, `checkout-schema.test.ts`; đo index ở [perf/order-cart-version.md](perf/order-cart-version.md) | `ordering/application/service/{PlaceOrderService,QuoteCheckoutService}.java`, `ordering/domain/model/Order.java`, `ordering/domain/exception/{PriceChangedException,CartAlreadyOrderedException}.java`, `ordering/infrastructure/adapter/OrderPersistenceAdapter.java`, `cart/infrastructure/adapter/CartPersistenceAdapter.java`, `db/migration/V22__order_cart_version.sql`, `frontend/src/features/ordering/components/checkout-flow.tsx` |
| FR-ACC-04, NFR-SEC-01 | AUTH-03 Quên mật khẩu (M4 plan D-12) | Đầy đủ (API, email qua SMTP/Mailpit, hai trang web) | `PasswordResetTest`, `AccountTest`, `PasswordResetServicesTest`, `SmtpPasswordResetMailAdapterTest`, `AuthControllerTest`, `PasswordResetIT` (đua cùng link, vượt cỡ pool, link từ cấu hình chứ không từ `Host`), `password-reset-forms.test.tsx`, `auth-form.test.tsx`, `api-client.test.ts` | `identity/domain/model/PasswordReset.java`, `identity/application/service/{ForgotPasswordService,ResetPasswordService,PasswordResetLifecycle}.java`, `identity/infrastructure/adapter/{PasswordResetPersistenceAdapter,SmtpPasswordResetMailAdapter}.java`, `db/migration/V21__password_reset.sql`, `frontend/src/features/identity/components/password-reset-forms.tsx`, `frontend/src/app/(shop)/{forgot-password,reset-password}/page.tsx` |
| FR-ACC-05 | CUS-01 Sổ địa chỉ | Đầy đủ (API, trang `/account/addresses`, chọn ở checkout) | `AddressBookTest`, `AddressDetailsTest`, `PhoneNumberTest`, `ShippingAddressTest`, `AddressBookServicesTest`, `AddressBookControllerTest`, `AddressBookIT` (của người khác → 404, địa chỉ thứ 11 → 409, 20 lần thêm cùng lúc → đúng 10 và một mặc định, vượt cỡ pool, FK mặc định khác sổ bị DB từ chối), `address-book-manager.test.tsx`, `saved-address-picker.test.tsx`, `checkout-schema.test.ts` | `customer/domain/model/{AddressBook,Address,AddressDetails}.java`, `customer/application/service/*`, `customer/infrastructure/adapter/AddressBookPersistenceAdapter.java`, `customer/infrastructure/restapi/AddressBookController.java`, `common/domain/model/PhoneNumber.java`, `db/migration/V23__customer_address_book.sql`, `frontend/src/features/customer/**`, `frontend/src/shared/lib/address-fields.ts` |
| FR-CART-05 | CART-03 Cảnh báo ở giỏ | Đầy đủ (API, web). Giá tính lại sẵn từ CART-01 (BD-08); CART-03 thêm mức tồn từng dòng | `StockItemTest` (đủ / thiếu / hết theo số lượng), `CheckStockServiceTest`, `CartServicesTest` (một lần hỏi kho cho cả giỏ, dòng ngừng bán không hỏi, sửa số lượng thì cờ đổi theo), `CartControllerTest`, `CartIT` (kho giảm sau khi thêm → `SHORT`/`OUT`, giảm số lượng → `IN_STOCK`), `stock-warnings.test.tsx`, `use-place-order.test.tsx` | `inventory/domain/model/{StockItem,StockCoverage}.java`, `inventory/application/{port/driving/CheckStockUseCase,service/CheckStockService}.java`, `cart/application/service/CartViewAssembler.java`, `cart/infrastructure/restapi/uidto/response/CartResponse.java`, `frontend/src/features/cart/components/{cart-line-item,cart-summary}.tsx` |
| FR-ACC-01, FR-ACC-02 (web) | WEB-12 Đăng ký, đăng nhập trên web | Đầy đủ | `session.test.ts`, `auth-form.test.tsx`, `account-menu.test.tsx`, `next-path.test.ts`, `AuthControllerTest`, `e2e/tests/account.spec.ts` | `frontend/src/shared/lib/{session,api-client,http}.ts`, `frontend/src/features/identity/*`, `identity/infrastructure/restapi/SessionCookies.java` |
| FR-ACC-02, NFR-SEC-03 (cookie) | AUTH-02 Đăng nhập, phiên, phân quyền | Đầy đủ cùng WEB-12 | `SessionTest`, `SignInServicesTest`, `SignInIT`, `AccessControlIT`, `AuthControllerTest`, `JwtKeyTest`, `PasswordAdaptersTest`, `GlobalExceptionHandlerTest` | `identity/domain/model/{Session,RefreshToken,TokenUse}.java`, `identity/application/service/{SessionLifecycle,LoginService,RefreshSessionService,LogoutService}.java`, `identity/infrastructure/security/*`, `db/migration/V16__session.sql` |
| FR-ACC-01, NFR-SEC-01 | AUTH-01 Đăng ký | Đầy đủ cùng WEB-12 | `RawPasswordTest`, `AccountTest`, `RegisterAccountServiceTest`, `PasswordAdaptersTest`, `PasswordHashingStarvationTest`, `AuthControllerTest`, `RegisterAccountIT` | `identity/domain/model/{Account,RawPassword,Role}.java`, `identity/application/service/RegisterAccountService.java`, `identity/infrastructure/adapter/{AccountPersistenceAdapter,PasswordHasherAdapter,CommonPasswordsFileAdapter}.java`, `identity/infrastructure/restapi/AuthController.java`, `db/migration/V15__identity.sql` |

### 8.5. M5 — Triển khai và quản trị (`v0.6.0`)

| Yêu cầu | Story | Mức | Test | Code |
|---|---|---|---|---|
| NFR-OPS-01, NFR-SEC-02 (chuẩn bị: image để deploy và quét) | INF-08 Image backend, frontend | Image và compose chạy trên máy; quét lỗ hổng, đẩy registry ở INF-09 | Kiểm tay: đơn COD qua nginx của `docker-compose.stack.yml`, khởi động không mạng, `docker history`; `stripe-key.test.ts`, `card-payment.test.tsx`, `payment-step.test.tsx` | `backend/Dockerfile`, `frontend/Dockerfile`, `infra/docker/docker-compose.stack.yml`, `infra/docker/nginx/stack.conf`, `frontend/src/features/ordering/lib/stripe-key.server.ts` |
| NFR-SEC-02 (một phần: quét image), NFR-OPS-01 (chuẩn bị: image theo digest để deploy, rollback) | INF-09 Pipeline image | Một phần: Trivy quét image, chưa có SAST (CodeQL) và quét dependency ở PR | CI: job `image` (PR, `main`), `smoke`, `scan` (`main`); kiểm tay: actionlint, smoke và Trivy trên image build ở máy | `.github/workflows/backend.yml`, `.github/workflows/frontend.yml`, `.trivyignore`, `backend/Dockerfile`, `frontend/Dockerfile` |
| NFR-OPS-01 (một phần), NFR-SEC-03 (HTTPS, sau proxy) | INF-10 Staging | Đầy đủ trên staging, trừ "deploy không downtime": một instance nên API gián đoạn lúc đổi bản. Tự deploy khi gộp vào `main`; rollback 85 giây | `infra/staging/scripts/smoke.sh`; kiểm tay: gia hạn chứng chỉ, backup và khôi phục, rollback | `infra/staging/`, `docs/runbooks/staging.md` |
| NFR-AVAIL-01 (chuẩn bị), NFR-OPS-01 (tắt êm) | INF-11 Metrics, kiểm tra còn sống | Một phần: số đo, log JSON, readiness, tắt êm đã thử ở máy dev; UptimeRobot kiểm staging, đếm 99,5% từ 2026-12-17 | `StrideShopApplicationIT`, `infra/staging/scripts/smoke.sh`; kiểm tay: mất DB, tắt app giữa request | `backend/src/main/resources/application.yml`, `infra/staging/`, `docs/runbooks/staging.md` §7 |
| FR-ORD-01 (đếm theo năm), NFR-CONS-01 | ORD-12 Mã đơn đếm theo năm | Đầy đủ: mỗi năm từ 1, không trùng khi đặt cùng lúc, không lỗ khi đơn hỏng; trần 999.999 đơn một năm | `OrderNumberCounterAdapterIT` (chuyển năm giờ Việt Nam, đếm lại, rollback trả số, 20 luồng đua, vượt trần, ngoài transaction), `CheckoutConcurrencyIT` (số liên tiếp qua checkout thật), `PlaceOrderServiceTest.stockRowsAreLocked_beforeTheOrderNumberIsTaken`, `OrderingSchemaIT` | `V24__order_number_per_year.sql`, `ordering/infrastructure/adapter/OrderNumberCounterAdapter.java`, `ordering/application/service/PlaceOrderService.java` |
| BD-07 (giỏ vãng lai), BD-09, FR-ACC-02 (phiên) | CART-06 Dọn giỏ vãng lai và phiên cũ | Đầy đủ: giỏ vãng lai quá 30 ngày, phiên kết thúc quá 30 ngày; giỏ đang trả thẻ và phiên sống được giữ | `AbandonedCartCleanupIT`, `EndedSessionCleanupIT`, `PurgeAbandonedCartsServiceTest`, `PurgeEndedSessionsServiceTest`; số đo [perf/session-cleanup.md](perf/session-cleanup.md) | `cart/infrastructure/scheduler/AbandonedCartCleanupJob.java`, `identity/infrastructure/scheduler/EndedSessionCleanupJob.java`, `ordering/infrastructure/adapter/OpenCheckoutJdbcAdapter.java`, `V25__refresh_token_session_index.sql` |
| NFR-PERF-01, NFR-PERF-02 | PERF-04 k6 trên staging | Đầy đủ: p95 danh sách 142 ms, chi tiết 95 ms ở 100 RPS; đặt đơn 127 ms ở 20 RPS ([perf/staging-k6.md](perf/staging-k6.md)) | `load-tests/catalog.js`, `load-tests/checkout.js` (chạy tay) | — |
| NFR-SEC-03 (cookie `Secure` mặc định, sau proxy), FR-ADM-01 (tài khoản `ADMIN` đầu tiên) | REV-05 Sửa sau review M4 ([review](reviews/2026-12-15-m4.md) R-1..R-3) | Cookie, `ADMIN` đầy đủ; HTTPS thật kiểm ở smoke test staging (INF-10) | `AccountTest`, `SignInServicesTest`, `AuthControllerTest`, `CartControllerTest` | `common/web/CookieValues.java`, `identity/application/service/CreateFirstStaffService.java`, `identity/infrastructure/config/AuthProperties.java`, `application.yml` (`forward-headers-strategy`) |
| FR-ADM-01 | ADM-01 API quản trị catalog | API đầy đủ cho danh mục, sản phẩm, phối màu, SKU; ảnh ở ADM-02; giao diện ở WEB-15 (chưa có màn hình danh mục, TD-29) | `AdminCatalogIT` (tạo → publish → hiện ở cửa hàng, ẩn từng cấp, mọi mã lỗi, `version` cũ, 20 admin cùng lúc, lọc danh sách), `ProductTest.AdminEdits`, `CategoryTest`, `AccessControlIT` | `catalog/domain/model/Product.java`, `catalog/application/service/ProductEditor.java`, `catalog/infrastructure/restapi/Admin{Category,Product}Controller.java`, `inventory/application/service/OpenStockService.java`, `V26__catalog_hide_and_version.sql` |
| FR-ADM-01 (ảnh), FR-CAT-03 | ADM-02 Ảnh sản phẩm | API đầy đủ, web hiển thị được; giao diện tải lên ở WEB-15; chưa thử với R2 thật | `ProductImageIT` (tải lên SeaweedFS thật → gắn → publish → khách thấy; sai loại, sai cỡ, hết hạn, CORS, file giả ảnh, `version` cũ), `ImageFormatTest`, `ImageKeyTest`, `ProductTest.AdminEdits`, `ImageStorageUnavailableTest`, `product-image.test.ts` | `catalog/domain/model/Image{Format,Key}.java`, `catalog/application/service/ChangeColorwayImagesService.java`, `catalog/infrastructure/adapter/S3ImageStorageAdapter.java`, `frontend/src/app/media/products/[file]/route.ts` |
| FR-ADM-02, NFR-CONS-01 (admin chỉnh kho lúc khách mua) | ADM-03 Tồn kho cho admin | Đầy đủ; giao diện ở WEB-15 | `StockAdjustmentConcurrencyIT` (50 khách và 50 lần giảm cùng lúc, sổ kho khớp tồn), `AdminStockIT` (gửi hai lần tính một, mọi mã lỗi, sổ ghi ai và vì sao), `StockAdjustmentTest` | `inventory/infrastructure/adapter/StockAdjustmentJdbcAdapter.java`, `inventory/application/service/AdjustStockService.java`, `V27__stock_adjustment.sql` |
| FR-ORD-07, FR-ORD-09 (giao diện) | WEB-16 Màn hình đơn cho staff | Đầy đủ: danh sách, lọc, chi tiết, chuyển trạng thái, hủy; E2E: E2E-08 | `AdminOrderIT` (chi tiết; hủy từ màn hình cũ bị từ chối), `OrderCancellerTest`, `StaffTransitionTest`, `AccessControlIT`; `staff-orders.test.tsx` (lọc ↔ URL, nút theo `nextSteps`, 409, mất mạng), `staff-gate.test.tsx` | `ordering/application/service/GetStaffOrderService.java`, `frontend/src/features/ordering/components/staff-order*.tsx`, `identity/components/staff-gate.tsx`, [perf](perf/staff-orders.md) |
| FR-ADM-01, FR-ADM-02 (giao diện) | WEB-15 Màn hình sản phẩm cho admin | Danh sách, tạo, sửa, phối màu, ảnh, size, tồn kho, publish, cửa hàng đổi ngay; chưa có màn hình danh mục (TD-29); E2E: E2E-06 | `AdminCatalogIT` (ai sửa gần nhất, tồn kho từng SKU), `AccessControlIT`; `admin-product-page.test.tsx` (không đè lên người khác, ảnh, kho không cộng hai lần), `admin-product-schema.test.ts`, `admin-product-list.test.tsx`, `refresh-shop.test.ts`, `staff-gate.test.tsx` | `frontend/src/features/catalog/hooks/use-product-editor.ts`, `catalog/components/admin/*.tsx`, `catalog/api/refresh-shop.server.ts`, `catalog/application/service/AdminProductQueryService.java`, `V28__product_updated_by.sql` |
| FR-CHK-07, FR-ORD-05, FR-SRCH-05, FR-SRCH-06, WISH-01 — kiểm đầu-cuối | QA-05 | E2E-11, E2E-12 | `guest-checkout.spec.ts`, `search.spec.ts` | `e2e/docker-compose.yml`, `e2e/scripts/start-backend.mjs` |
| TD-26 | INF-12 · Giữ bản đang chạy, rollback và có tag | Script mặc định chỉ liệt kê | `test_retention.py` | `infra/staging/scripts/retention.py` |
| FR-ADM-01, FR-ADM-02, FR-ORD-07, FR-ORD-09 — kiểm đầu-cuối | QA-04 | Đầy đủ | `e2e/tests/admin-catalog.spec.ts` (E2E-06), `staff-orders.spec.ts` (E2E-08) | `e2e/support/staff.ts`, `e2e/support/image.ts`, `e2e/docker-compose.yml` (kho ảnh) |
| FR-SRCH-03 (`top_sellers`), BD-09, NFR-CONS-01 (không deadlock) | REV-06 Sửa sau review toàn dự án ([review](reviews/2026-12-17-whole-project.md)) | Đầy đủ. Trước đó không nơi nào ghi `sold_count` nên "Bán chạy" chỉ đúng với dữ liệu seed | `RecordSalesServiceIT`, `SalesCountConsumerTest`, `PendingOrderCloserTest`, `OrderCancellationIT` (hủy trong lúc đặt lại; số bán sau khi đặt và hủy) | `catalog/infrastructure/adapter/ColorwaySalesJdbcAdapter.java`, `ordering/infrastructure/event/SalesCountConsumer.java`, `ordering/application/service/PendingOrderCloser.java` |
| FR-CHK-05, FR-CHK-07, BD-13 (việc sau khi đơn commit không mất) | EVT-01 Transactional outbox ([ADR-0014](adr/0014-transactional-outbox.md)) | Đầy đủ; email thật ở NOTI-01 | `OutboxIT` (rollback, app chết sau commit, chết giữa hai bên nhận, hai instance cùng lúc, giao trùng, một bên lỗi, bỏ cuộc và chạy lại, dọn dẹp), `OutboxRelayTest`, `IdempotencyIT` (app chết ngay sau commit, gửi lại vẫn nhận đúng đơn), `OrderConsumersTest`, `StripeWebhookIT`; `kill -9` thật và đo tải: [perf/outbox.md](perf/outbox.md) | `common/messaging/outbox/*.java`, `common/web/idempotency/IdempotentResponseRecorder.java`, `ordering/infrastructure/event/*Consumer.java`, `V29__outbox.sql` |
| FR-CHK-07 (giao sự kiện, thử lại, hàng chờ lỗi) | EVT-02 RabbitMQ ([ADR-0015](adr/0015-rabbitmq-after-outbox.md)) | Đầy đủ; email thật ở NOTI-01 | `OutboxIT` (tắt RabbitMQ rồi gửi 10 sự kiện; một bên lỗi; vào queue lỗi và chạy lại; broker giao hai lần; loại sự kiện không ai nhận), `OutboxRelayTest` (broker tắt không tính là lần hỏng); thử với app thật: [perf/outbox.md](perf/outbox.md#4-rabbitmq-evt-02) | `common/messaging/outbox/Event{Topology,Broker,Receiver}.java`, `OutboxRelay.java`, `OutboxMetrics.java`, `infra/*/rabbitmq/enabled_plugins` |
| BD-09 (bỏ), BD-12, BD-14, BD-15, FR-CART-05, FR-CHK-01, FR-CHK-04, FR-ORD-07 (tìm đơn) | REV-07 Sửa sau review luồng và kỹ thuật ([review](reviews/2026-12-18-flow-and-tech.md), [ADR-0016](adr/0016-cart-leaves-at-order.md)) | Đầy đủ | `PlaceOrderServiceTest`, `PendingOrderCloserTest`, `CancelOrderServiceTest`, `CartServicesTest`, `CartTest`, `StaffOrderFilterTest`, `EventSubscriptionsTest`, `ShippingPolicyControllerTest`, `CheckoutConcurrencyIT` (8 tab một giỏ, chỉ còn khóa lạc quan của giỏ), `ReservationExpiryIT`, `OrderCancellationIT`, `AdminOrderIT`, `OutboxIT` (xóa queue của bên nhận đã bỏ, dấu chống lặp 30 ngày), `OrderingSchemaIT`; web `checkout-flow.test.tsx`, `use-place-order.test.tsx`, `use-cart.test.tsx`, `cancel-order.test.tsx`, `stock-warnings.test.tsx`; E2E-09, E2E-10 | `ordering/application/service/{PlaceOrderService,PendingOrderCloser,CancelOrderService}.java`, `cart/application/service/{RemovePurchasedItemsService,RestoreCartItemsService}.java`, `common/messaging/outbox/RetiredQueues.java`, `pricing/infrastructure/restapi/ShippingPolicyController.java`, `db/migration/V30__one_cart_guard.sql`, `frontend/src/features/cart/lib/cart-sync.ts`, `frontend/src/features/ordering/lib/checkout-draft.ts` |
| BD-11, FR-ORD-06 (hoàn tiền), FR-CHK-03 (báo thiếu ở báo giá), NFR-SEC-04 (một phần: theo IP ở nginx staging cho đăng nhập, đăng ký, quên mật khẩu, đặt đơn; chưa có giới hạn chung 100 req/phút, chưa có IT), FR-CART-05 | REV-08 Sửa theo deep review sau REV-07 ([m6-plan](sprints/m6-plan.md#rev-08--sửa-theo-deep-review-sau-rev-07-13-sp-thêm-giữa-sprint)) | Đầy đủ, trừ NFR-SEC-04 một phần | `StripePaymentProviderTest`, `RefundPaymentServiceTest`, `LatePaymentRefunderTest`, `RetryPendingRefundsServiceTest`, `PaymentRecorderTest`, `QuoteCheckoutServiceTest`, `CartTest`, `CartServicesTest`, `IdempotencyIT`, `OrderCancellationIT`, `StripeWebhookIT`, `ReservationExpiryIT`; web `cancel-order.test.tsx`, `card-payment.test.tsx`, `checkout-flow.test.tsx`, `stock-warnings.test.tsx` | `payment/infrastructure/adapter/{StripePaymentProvider,LateRefundsJdbcAdapter}.java`, `payment/application/service/{RefundPaymentService,RetryPendingRefundsService}.java`, `cart/application/service/RestoreCartItemsService.java`, `cart/infrastructure/adapter/MergedCartsJdbcAdapter.java`, `common/web/idempotency/IdempotencyStore.java`, `db/migration/{V31__late_refund,V32__cart_restore_notice}.sql`, `infra/staging/nginx/templates/staging.conf.template` |
| FR-CHK-07, FR-ORD-08 (email khi xác nhận, gửi đi, giao xong, hủy) | NOTI-01 Email đơn hàng | Đầy đủ; xem email thật trong Mailpit và `kill -9` ở QA-05 | `OrderEmailIT` (đi hết outbox và RabbitMQ tới bộ gửi mail giả `SentMails`: COD xác nhận, gửi, giao mỗi lần một email; thẻ chỉ xác nhận khi đã trả, hủy nói tiền sẽ hoàn; đơn thẻ bỏ dở không có email; khách vãng lai nhận link tra cứu, tên có HTML được escape), `SmtpOrderMailAdapterTest` (nội dung từng email, mẫu thật), `EventDeliveryTest` (đã làm thì không gửi lại, lỗi thì không ghi dấu), `OrderEmailConsumerTest`, `SendOrderEmailServiceTest`, `OrderTest` (`OrderShippedEvent`) | `notification/`, `templates/mail/order-update.html`, `common/messaging/outbox/EventDelivery.java` (`worksOutsideDatabase`), `ordering/domain/event/OrderShippedEvent.java`, `ordering/application/service/GetOrderForEmailService.java` |
| FR-ORD-05, BD-15 (tra cứu đơn bằng mã + email, che bớt) | ORD-13 Tra cứu đơn | Đầy đủ; giới hạn 10 lần/phút mỗi IP ở nginx staging | `OrderLookupIT` (che, đơn tài khoản cùng luật, mọi cách sai cùng một 404, thiếu trường 400), `OrderDetailViewTest`, `AccessControlIT`; `order-lookup.test.tsx` | `ordering/infrastructure/restapi/OrderLookupController.java`, `ordering/application/service/LookUpOrderService.java`, `OrderAccess.java` (`openWithEmail`), `OrderDetailView.java` (`masked`), `frontend/src/features/ordering/components/order-lookup.tsx`, `infra/staging/nginx/templates/staging.conf.template` |
| FR-ORD-06, BD-11 (hoàn tiền không kẹt), NFR (gọi cổng có hạn) | PAY-01 Gọi Stripe có hạn, hoàn tiền biết lùi | Đầy đủ (TD-15, TD-19, TD-23) | `RefundBackoffIT` (60 khoản hỏng không chặn khoản 61, tiền về muộn cũng lùi), `RetryPendingRefundsServiceTest`, `ExpireOverdueOrdersServiceTest` (hết giờ thì dừng), `StripePaymentProviderTest` (Stripe treo), `PaymentPropertiesTest`, `PaymentPersistenceAdapterIT` | `db/migration/V33__refund_backoff.sql`, `payment/application/service/RetryPendingRefundsService.java`, `payment/infrastructure/adapter/PendingRefundsJdbcAdapter.java`, `LateRefundsJdbcAdapter.java`, `payment/infrastructure/config/PaymentProperties.java` (`worstCallTime`) |
| FR-SRCH-05 (tìm theo tên, dòng, màu; gõ sai nhẹ, không dấu: D-10) | SRCH-01 đo, SRCH-02 API ([ADR-0017](adr/0017-search-in-postgresql.md)) | WEB-17 hiển thị kết quả trên `/search?q=`. Chưa sắp theo độ liên quan. Chữ tìm được trễ tối đa 1 phút | `filters.test.ts`, `filter-sheet.test.tsx`, `e2e/tests/search.spec.ts`, `SearchIT` ("aero runer" ra "Aero Runner", "giay chay bo" như có dấu, nhãn màu "den", từ của sản phẩm nháp không gợi ý, kết hợp bộ lọc, làm mới bắt được đổi tên, ẩn, xóa), `SearchIndexJobIT`, `ProductSearchCriteriaTest` (`q` tối đa 100 ký tự), `SearchTermsTest`, `TsQueryTest`, `ProductSearchQueryServiceTest`, `ProductSearchControllerTest`; số đo: [perf/search.md](perf/search.md) | `db/migration/V34__search_index.sql`, `search/infrastructure/adapter/{SearchTerms,SearchIndex,ProductListing}JdbcAdapter.java`, `TsQuery.java`, `search/infrastructure/scheduler/SearchIndexJob.java`, `frontend/src/app/(shop)/search/page.tsx`, `frontend/src/features/search/components/product-listing-view.tsx` |
| FR-SRCH-06 (số kết quả mỗi giá trị lọc, mỗi nhóm bỏ qua chính nó: D-9) | SRCH-02 `GET /products/facets` | WEB-17 hiển thị số đếm trên cả trang danh mục và tìm kiếm. Số đếm trễ tối đa 1 phút, trang không có chữ nhớ thêm 60 giây | `filters.test.ts`, `filter-sheet.test.tsx`, `e2e/tests/search.spec.ts`, `SearchIT` (đếm khi chưa lọc, chọn đen vẫn thấy trắng, số trên một giá trị bằng `totalElements` khi bấm vào, hết hàng thì size biến mất, cache trang danh mục), `FacetCountsServiceTest`, `ProductSearchControllerTest` | `search/infrastructure/adapter/FacetCountsJdbcAdapter.java`, `search/application/service/FacetCountsService.java`, `search/infrastructure/restapi/ProductSearchController.java`, `frontend/src/features/search/{api/facets.ts,components/filter-panel.tsx,components/filter-sheet.tsx}` |
| FR-SRCH-07 (gợi ý từ 2 ký tự, tối đa 8, < 200 ms) | SRCH-03 | Đầy đủ; p95 trên staging đo ở QA cuối M6 (máy dev: HTTP p95 ≤ 47 ms ở 15.000 sản phẩm) | `SearchIT` (đầu từ, không dấu, mỗi sản phẩm một dòng, bán chạy trước, tối đa 8, sản phẩm vừa ẩn không gợi ý), `SuggestProductsServiceTest`, `SearchSuggestionControllerTest`, `search-box.test.tsx` (debounce, hủy request cũ, trả lời muộn không đè, bàn phím, Esc); số đo: [perf/search.md](perf/search.md) §5 | `search/infrastructure/adapter/ProductSuggestionJdbcAdapter.java`, `search/infrastructure/restapi/SearchSuggestionController.java`, `frontend/src/features/search/components/search-box.tsx`, `hooks/use-suggestions.ts` |
| FR-WISH-01, FR-WISH-02 (yêu thích theo phối màu, gộp khi đăng nhập) | WISH-01 | Nút tim trên thẻ và PDP, `/wishlist` cho cả khách và thành viên. Giữ mã ngừng bán để khách có thể bỏ | `WishlistTest`, `WishlistServicesTest`, `WishlistControllerTest`, `WishlistJdbcAdapterIT`, `WishlistIT`, `AccessControlIT`, `wishlist.test.tsx`, `auth-form.test.tsx`, `e2e/tests/wishlist.spec.ts` | `cart/domain/model/Wishlist.java`, `cart/application/service/{WishlistQuery,AddWishlistItem,RemoveWishlistItem,MergeWishlist}Service.java`, `cart/infrastructure/restapi/WishlistController.java`, `frontend/src/features/cart/{components/wishlist.tsx,lib/guest-wishlist.ts}`, `frontend/src/features/search/components/wishlist-contents.tsx` |
| Đối chiếu Concept A trên desktop và mobile, thanh toán thẻ và danh mục mẫu | UX-03 | search.spec.ts, catalog-status.spec.ts, card-payment.test.tsx, admin-product-page.test.tsx, kiểm tra staging và Stripe test |
| Concept A cho cửa hàng và quản trị, bộ ảnh theo loại và màu | UX-02 | home-hero.test.tsx, product-image.test.ts, admin-product-page.test.tsx, catalog-status.spec.ts và kiểm tra responsive |
| Giao diện di động, tìm kiếm, giỏ hàng, thanh toán, tài khoản và quản trị | UX-01 | Kiểm tra bố cục 320 px, tồn kho, phí, cổng giả, tìm lại và liên kết đặt lại mật khẩu | Playwright trong `e2e/tests`, `password-reset-forms.test.tsx`, `stock-warnings.test.tsx` | `frontend/src/features` |
