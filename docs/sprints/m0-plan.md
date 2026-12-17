# Kế hoạch M0 — Nền móng domain

| | |
|---|---|
| **Mục tiêu M0** | Toàn bộ quy tắc nghiệp vụ cốt lõi viết bằng Java thuần, có test, CI xanh — trước khi đụng tới Spring, DB, UI |
| **Lịch** | 3 sprint × 2 tuần (~25 giờ/sprint). Roadmap ban đầu ghi 2 sprint; thêm Sprint 3 để làm Reservation, Cart domain và đóng mốc (xem §5) |
| **Velocity** | Sprint 1: 13 SP · Sprint 2: 12 SP · Sprint 3: 12 SP (xem [§6 Retro](#6-retro-m0)) |
| **Repo** | https://github.com/hungle123-dev/strideshop (private) |
| **Kết quả** | ✅ Hoàn thành — phát hành [`v0.1.0`](https://github.com/hungle123-dev/strideshop/releases/tag/v0.1.0) ngày 2026-12-10 |

## 1. Tiêu chí hoàn thành M0 (Exit criteria)

- [x] Domain có đủ: `Money`, `Product/Colorway/Sku`, `StockItem`, `Order` + `OrderStatus`, `PricingRule` chain + `PromoCode`, `Reservation`, `Cart`.
- [x] `./mvnw verify` xanh trên GitHub Actions (không chỉ trên máy).
- [x] Coverage line + branch ≥ 80%; mutation score (PIT) ≥ 60% cho `..domain..` — thực tế 98%, gate nâng lên 80%.
- [x] ArchUnit: domain không phụ thuộc framework; module chỉ gọi nhau qua `api`/`shared`; không vòng.
- [x] Mỗi story có test gắn mã yêu cầu; ma trận truy vết trong [02 §8](../02-srs.md#8-ma-trận-truy-vết-mẫu) được cập nhật.
- [~] `main` được bảo vệ (bắt buộc PR + CI xanh) — **một phần**: GitHub không cho bật với repo private gói Free, thay bằng hook pre-push (TD-04).
- [x] Tag `v0.1.0`; CHANGELOG.

## 2. Tổng quan

| Sprint | Mục tiêu | Story | SP | Trạng thái |
|---|---|---|---|---|
| 1 | Repo, CI, domain catalog & tồn kho | INF-01..03, DOM-01..03 | 13 | ✅ Xong (`76dff6b`) |
| 2 | Đơn hàng và tính giá | DOM-04, DOM-05, DOM-06 | 12 | ✅ Xong (PR #1, #2, #3) |
| 3 | Reservation, giỏ hàng, chất lượng, phát hành v0.1.0 | DOM-07, DOM-08, QA-01, INF-04, REL-01 | 12 | ✅ Xong (PR #4–#7, #12, REL-01) |

---

## 3. Sprint 2 — "Đặt được một đơn hàng hợp lệ trên giấy"

**Sprint goal**: có `Order` aggregate với state machine đầy đủ và bộ tính giá cho ra `PriceBreakdown` đúng, kể cả mã giảm giá và phí ship.

**Đọc trước**: [G3.05 Pattern hành vi (State, Strategy, Chain)](file:///D:/LearningSE/Lessons/gd3-thiet-ke/05-pattern-behavioral.md), [G3.01 SOLID (Open/Closed)](file:///D:/LearningSE/Lessons/gd3-thiet-ke/01-nguyen-ly.md), [G3.09 DDD](file:///D:/LearningSE/Lessons/gd3-thiet-ke/09-ddd.md), [03 §2.4, §4, §5](../03-domain-model.md).

### DOM-06 — Value object dùng chung: `Email`, `ShippingAddress`, `OrderNumber` (2 SP)

Làm trước vì DOM-04 cần.

| | |
|---|---|
| Vị trí | `shared/domain/Email.java`; `ordering/domain/ShippingAddress.java`, `OrderNumber.java` |
| Acceptance | `Email` chuẩn hóa lowercase + trim, từ chối định dạng sai · `ShippingAddress` bắt buộc tên, SĐT (10–11 số), dòng địa chỉ, tỉnh · `OrderNumber` dạng `SS-YYYY-NNNNNN`, tạo từ năm + số thứ tự, parse ngược được |
| FR | FR-ORD-01, FR-CHK-01 |

### DOM-04 — `Order` aggregate + `OrderStatus` state machine (5 SP)

| | |
|---|---|
| Vị trí | `ordering/domain/`: `Order`, `OrderId`, `OrderLine`, `OrderStatus`, `PaymentMethod`, `StatusChange`, `InvalidOrderTransitionException` |
| FR | FR-ORD-01..03, FR-ORD-06, FR-ORD-07, FR-CHK-09 |

Acceptance criteria:
- `Order.place(...)` nhận danh sách `OrderLine` (snapshot tên, màu, size, ảnh, đơn giá, số lượng) và các khoản tiền `subtotal`, `discount`, `shippingFee`.
  - Ít nhất 1 dòng; số lượng mỗi dòng 1–5.
  - Bất biến: `subtotal = Σ(unitPrice × qty)` và `total = subtotal − discount + shippingFee`; sai thì ném lỗi.
  - Thanh toán `CARD` → `PENDING_PAYMENT`; `COD` → `CONFIRMED_COD`.
- Có đủ các chuyển trạng thái theo [sơ đồ](../03-domain-model.md#4-state-machine-đơn-hàng): `markPaid`, `expire`, `cancel`, `startProcessing`, `ship(trackingNo)`, `deliver`, `requestReturn`, `markReturned`.
  - Chuyển sai trạng thái → `ORDER_INVALID_TRANSITION`.
  - `requestReturn` chỉ trong 30 ngày sau `deliver`.
- Mỗi lần chuyển trạng thái ghi `StatusChange(from, to, at, note)` vào lịch sử.
- `cancel` trên đơn `PAID` đánh dấu `refundRequired = true`.
- Aggregate thu domain event (`OrderPlaced`, `OrderPaid`, `OrderCancelled`, `OrderDelivered`) và trả ra qua `pullEvents()` (chuẩn bị cho outbox ở M6).
- Test: bảng tham số (`@ParameterizedTest`) cho **mọi cặp** (trạng thái, hành động): hợp lệ thì chuyển đúng, không hợp lệ thì ném lỗi.

> Ràng buộc kiến trúc: `ordering.domain` **không** import `pricing.domain`. Order chỉ nhận `Money`; việc tính giá do application layer ghép ở M3.

### DOM-05 — Pricing chain + `PromoCode` (5 SP)

| | |
|---|---|
| Vị trí | `pricing/domain/`: `PricingContext`, `PricedLine`, `PriceBreakdown`, `PricingRule`, `SubtotalRule`, `PromoCodeRule`, `ShippingRule`, `ShippingPolicy`, `PriceCalculator`, `PromoCode`, `DiscountType` |
| FR | FR-CHK-09, FR-CHK-10, FR-PROMO-01..02, FR-CAT-10, BD-04 |

Acceptance criteria:
- `PriceCalculator(List<PricingRule>)` chạy lần lượt các rule và trả `PriceBreakdown{subtotal, discount, shippingFee, total, appliedPromoCode}`.
- `SubtotalRule`: tổng `effectivePrice × qty` của các dòng.
- `PromoCodeRule`: chỉ áp lên các dòng **không** `promotionExcluded` và nằm trong phạm vi category của mã.
  - Loại `PERCENT` làm tròn half-up; loại `FIXED` không vượt quá số tiền được giảm.
  - Mã hết hạn → `PROMO_CODE_EXPIRED`; hết lượt → `PROMO_CODE_EXHAUSTED`; chưa đủ giá trị tối thiểu hoặc không có dòng hợp lệ → `PROMO_CODE_INVALID`.
- `ShippingRule`: miễn phí nếu là member hoặc `subtotal − discount ≥ ngưỡng`; còn lại tính phí cố định.
- Thêm rule mới **không** phải sửa `PriceCalculator` (Open/Closed) — có test minh họa bằng một rule giả.
- `PromoCode.redeem()` tăng `usedCount` và không cho vượt `maxUses`. Concurrency thật xử lý ở DB (M6).

### Thứ tự làm và nhánh

```
feat/DOM-06-value-objects ──► feat/DOM-04-order-state-machine ──► feat/DOM-05-pricing-chain
```

Mỗi story là 1 PR vào `main`, CI phải xanh trước khi gộp bằng rebase.

**Demo cuối sprint**: chạy một test kịch bản "giỏ 2 đôi, 1 đôi bị loại khỏi khuyến mãi, mã giảm 10%, member nên free ship → `PriceBreakdown` → `Order.place` → `markPaid` → `ship` → `deliver`".

---

## 4. Sprint 3 — "Đóng M0"

**Sprint goal**: hoàn thiện domain cho checkout (reservation, giỏ hàng), nâng chất lượng test, bảo vệ `main`, phát hành `v0.1.0`.

**Đọc trước**: [G4.12 Idempotency](file:///D:/LearningSE/Lessons/gd4-backend/12-idempotency-retry.md), [G5.05 Chất lượng code, mutation testing](file:///D:/LearningSE/Lessons/gd5-kiem-thu/05-chat-luong-code.md), [G1.03 SemVer, Conventional Commits](file:///D:/LearningSE/Lessons/gd1-cong-cu/03-branching-commit.md), [ADR-0005](../adr/0005-inventory-reservation.md).

### DOM-07 — `Reservation` aggregate (3 SP)

- Vị trí `inventory/domain/`: `Reservation`, `ReservationLine`, `ReservationStatus`, cùng một domain service `StockReserver`.
- FR: FR-CHK-02..04.
- Acceptance criteria:
  - `StockReserver.reserveAll(lines, stockItems, now, ttl)` là **all-or-nothing**: nếu một dòng thiếu hàng thì không `StockItem` nào bị thay đổi, và lỗi trả về **danh sách mọi SKU thiếu**.
  - Các dòng được xử lý theo thứ tự `skuId` tăng dần, cùng thứ tự với khi lock DB ở M3.
  - `Reservation` có `expiresAt = now + 15'`, `isExpired(now)`, `release()` và `commit()`. Mỗi thao tác chỉ chạy một lần: gọi lại khi đã ở trạng thái cuối thì ném lỗi.

### DOM-08 — `Cart` aggregate (3 SP)

- Vị trí `cart/domain/`: `Cart`, `CartId`, `CartLine`.
- FR: FR-CART-01, FR-CART-02, FR-CART-04.
- Acceptance criteria:
  - `addItem(skuId, qty)` cộng dồn nếu SKU đã có; mỗi SKU tối đa 5 (`CART_LINE_LIMIT_EXCEEDED`).
  - Có `changeQuantity`, `removeItem` và `clear`.
  - `mergeFrom(guestCart)` cộng số lượng và cắt về giới hạn 5.
  - Cart **không lưu giá** (BD, [03 §2.3](../03-domain-model.md#23-shopping-module-cart)).

### QA-01 — Mutation testing với PIT (2 SP)

- Thêm `pitest-maven` (có sẵn trong `~/.m2`: 1.30.2) + `pitest-junit5-plugin`, áp cho `com.strideshop.*.domain.*`.
- Ngưỡng `mutationThreshold` 60% (thực tế đặt 80% vì điểm đạt 98%, xem [báo cáo](../perf/m0-mutation-report.md)). Chạy trong một job CI riêng (chậm hơn `verify`).
- Ghi kết quả và những mutant còn sống đáng chú ý vào `docs/perf/m0-mutation-report.md`; viết thêm test để diệt chúng.

### INF-04 — Bảo vệ `main` + CI chạy thật (2 SP)

- Xác nhận workflow `backend` chạy xanh trên GitHub. Lần push đầu tiên không kích hoạt được vì bộ lọc `paths` không áp dụng cho nhánh mới; PR đầu tiên sẽ kích hoạt.
- Branch protection cho `main`: bắt buộc PR, bắt buộc check `backend / verify` xanh, không cho force push.
  - **Thực tế:** GitHub không cho bật với repo private gói Free (403). Thay bằng hook `.githooks/pre-push` chặn push/force push/xóa `main` ([docs/10 §1](../10-devops.md#1-quy-trình-git)).
- Thêm Dependabot (`.github/dependabot.yml`) cho Maven và GitHub Actions.
- Thêm badge CI vào README.

### REL-01 — Phát hành `v0.1.0` (2 SP)

- Cập nhật ma trận truy vết ([02 §8](../02-srs.md#8-ma-trận-truy-vết-mẫu)) cho mọi FR đã có domain + test.
- Tạo `CHANGELOG.md` (Keep a Changelog), tag `v0.1.0`, tạo GitHub Release.
- Retro M0: velocity thực tế so với ước lượng, điều chỉnh kế hoạch M1 trong [13](../13-roadmap-backlog.md).

---

## 5. Rủi ro và điều chỉnh phạm vi

| Rủi ro | Xử lý |
|---|---|
| Sprint 2 = 12 SP, gần velocity 13 | Nếu trễ, cắt `pullEvents()` (domain event) của DOM-04 sang M6 |
| DOM-07, DOM-08 vốn thuộc M2–M3 | Đưa vào M0 vì là domain thuần, giúp M3 nhẹ hơn. Có thể dời nếu muốn vào Spring sớm |
| PIT chậm hoặc không chạy với JDK 26 local | Chạy PIT trên CI (JDK 21); local thì dùng `-DtargetClasses` cho một module |
| Tự viết hay để AI viết domain? | [13 §6](../13-roadmap-backlog.md#6-dùng-ai-coding-tools-có-kiểm-soát) khuyên tự viết domain M0. Cách gợi ý: AI viết **test** (acceptance criteria), bạn viết code cho test pass, rồi nhờ review |

---

## 6. Retro M0

### 6.1. Số liệu

| | Kế hoạch | Thực tế |
|---|---|---|
| Story | 14 (INF-01..04, DOM-01..08, QA-01, REL-01) | 14, không cắt story nào (giữ cả domain events của DOM-04) |
| Story point | 37 (13 + 12 + 12) | 37 |
| Thời gian | 3 sprint × 2 tuần | Toàn bộ M0 làm xong trong một ngày (2026-12-10), do Claude Code viết phần lớn code |
| Test | — | 350 test; coverage line 97%+, branch 98%+; mutation 98% |
| PR | — | #1–#14 (4 PR Dependabot; #10, #11 được thay bằng #13, #14) |

**Velocity không dùng được để lập kế hoạch M1**: con số trên phản ánh tốc độ của AI, không phải của người. Ước lượng M1 nên giữ theo giờ làm thực tế của bạn (~25 giờ/sprint).

### 6.2. Làm tốt

- TDD theo acceptance criteria trong kế hoạch: mỗi story có test trước, test tham số hóa cho state machine (80 cặp trạng thái × hành động).
- Ranh giới module được ArchUnit kiểm tra tự động; `ordering` và `pricing` không phụ thuộc nhau, kịch bản ghép module nằm trong test.
- PIT phát hiện 23 lỗ hổng test mà coverage 99% không thấy (chủ yếu điều kiện biên).
- Quy trình một nhánh – một PR – CI xanh – rebase-merge chạy đều cho mọi story.

### 6.3. Vấn đề gặp và cách xử lý

| Vấn đề | Xử lý | Bài học |
|---|---|---|
| google-java-format mới lỗi trên JDK 26 local | Ghim gjf 1.35.0 | CI dùng JDK 21; local nên dùng cùng JDK với CI |
| `./mvnw` thiếu quyền thực thi trên Linux CI | `git update-index --chmod=+x` | File tạo trên Windows cần set bit thực thi trong git |
| Bộ lọc `paths` làm check bắt buộc không chạy trên PR chỉ sửa docs | Bỏ `paths` cho `pull_request` | Check bắt buộc phải luôn chạy |
| Branch protection không có cho repo private gói Free | Hook pre-push local | Ghi thành nợ kỹ thuật TD-04 |
| Dependabot commit `mvnw.cmd` với CRLF trong repo | Renormalize trong PR thay thế | Xem diff của PR bot, không gộp mù |
| `UUID.compareTo` của Java khác thứ tự PostgreSQL | Sắp theo chuỗi hex, có test | Thứ tự khóa phải khớp DB để tránh deadlock |

### 6.4. Cần cải thiện

- **Trái với [13 §6](../13-roadmap-backlog.md#6-dùng-ai-coding-tools-có-kiểm-soát)**: tài liệu khuyên tự viết domain M0, nhưng thực tế AI viết gần hết. Trước M1, nên tự đọc lại và giải thích được từng aggregate (`Order`, `StockReserver`, `PriceCalculator`), hoặc tự viết lại một phần làm bài tập.
- Chưa có LICENSE.

### 6.5. Điều chỉnh cho M1

- M1 bắt đầu Spring Boot + PostgreSQL + Flyway: chuyển domain thành entity JPA qua adapter ở `infrastructure`, không thêm annotation JPA vào domain (ArchUnit sẽ chặn).
- Làm sớm trong M1: repository + migration cho `catalog` và `inventory`, Testcontainers trong CI (cần Docker trên runner — đã có sẵn ở `ubuntu-latest`).
- Đưa conditional UPDATE cho reserve (ADR-0005) vào M1 dưới dạng spike nhỏ, vì đây là phần rủi ro nhất của M3.
- Quyết định cách dựng lại aggregate từ DB (factory `restore`/reconstitute hay mapper truy cập package-private) trước khi viết repository đầu tiên (TD-06).
- Đổi version sang `0.2.0-SNAPSHOT` ở commit đầu tiên của M1.
