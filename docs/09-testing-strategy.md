# 09 — Chiến lược kiểm thử

| | |
|---|---|
| **Đọc trước** | [G5.01 Unit test](file:///D:/LearningSE/Lessons/gd5-kiem-thu/01-unit-test.md), [G5.02 TDD](file:///D:/LearningSE/Lessons/gd5-kiem-thu/02-tdd.md), [G5.03 Testcontainers](file:///D:/LearningSE/Lessons/gd5-kiem-thu/03-integration-test.md), [G5.04 E2E/contract/load](file:///D:/LearningSE/Lessons/gd5-kiem-thu/04-e2e-contract-load.md), [G5.05 Chất lượng code](file:///D:/LearningSE/Lessons/gd5-kiem-thu/05-chat-luong-code.md), [G5.06 Test plan](file:///D:/LearningSE/Lessons/gd5-kiem-thu/06-test-plan.md) |

## 1. Test pyramid

```
                 ▲   E2E (Playwright)              ~10 kịch bản luồng chính      chậm, đắt
                ▲▲▲  API (MockMvcTester)                     mỗi endpoint
              ▲▲▲▲▲▲ Integration (Testcontainers: PostgreSQL, SeaweedFS, RabbitMQ)  repository, transaction, concurrency
          ▲▲▲▲▲▲▲▲▲▲ Unit (JUnit 6 + AssertJ)  domain, pricing, state machine     nhanh, nhiều
   + Load test (k6) + Architecture test (ArchUnit) + Mutation test (PIT)
```

| Tầng | Phạm vi | Công cụ | Mục tiêu |
|---|---|---|---|
| Unit | `domain`, `application` (mock port) | JUnit 6, AssertJ, Mockito | Chạy < 10 s toàn bộ; coverage ≥ 80% |
| Integration | `infrastructure`, query, locking, Flyway | `@IntegrationTest` (cả context, một container PostgreSQL dùng chung) | DB **thật**, không H2 |
| API | Controller + security + error format | `@WebMvcTest` hoặc `@IntegrationTest` + `MockMvcTester` | Mỗi mã lỗi trong [06](06-api-design.md) có test |
| Architecture | Luật phụ thuộc module | ArchUnit | Không vi phạm |
| E2E | Luồng người dùng | Playwright | Guest checkout, member checkout, hủy đơn, admin tạo sản phẩm |
| Load | Hiệu năng trên staging | k6 | NFR-PERF |
| Mutation | Chất lượng test domain | PIT (job CI `mutation`) | Mutation score ≥ 80% ([báo cáo M0](perf/m0-mutation-report.md)) |

## 2. TDD cho phần lõi

Áp dụng TDD (red → green → refactor) **bắt buộc** cho: `Reservation`, `OrderStatus`, `PricingRule`, `Money`, `PromoCode`. Ví dụ ở `ReservationTest`: hàng đã bán trả về kho đúng một lần.

```java
@Test
void soldHold_returnsToStock_once() {
    Reservation sold = active();
    sold.commit();

    sold.returnToStock();

    assertThat(sold.getStatus()).isEqualTo(ReservationStatus.RETURNED);
    assertThatThrownBy(sold::returnToStock)
            .isInstanceOf(ReservationNotCommittedException.class)
            .hasFieldOrPropertyWithValue("code", "RESERVATION_NOT_COMMITTED");
}
```

Giữ, trừ, nhả hàng là câu UPDATE có điều kiện ở DB ([05 §5](05-database-design.md#5-concurrency-cho-tồn-kho-trái-tim-của-hệ-thống)), không phải method của `StockItem`, nên kiểm bằng integration test ở mục 3.

## 3. Test concurrency (quan trọng nhất)

Trích `CheckoutConcurrencyIT`: 20 khách, mỗi người một giỏ, cùng đặt 5 đôi cuối.

```java
@RepeatedTest(3)
void lastFivePairs_twentyBuyers_exactlyFiveOrders() throws Exception {
    List<UUID> carts = /* 20 giỏ, mỗi giỏ 1 đôi */;

    List<Outcome> outcomes = checkOutAtOnce(carts, PaymentMethod.COD);   // CountDownLatch thả cùng lúc

    assertThat(outcomes).filteredOn(o -> o == Outcome.PLACED).hasSize(PAIRS);
    assertThat(outcomes).filteredOn(o -> o == Outcome.SHORT).hasSize(BUYERS - PAIRS);
    assertThat(count("SELECT count(*) FROM ordering.orders")).isEqualTo(PAIRS);
    assertThat(stock()).isEqualTo("0|0");                                // on_hand|reserved
}
```

Các cuộc đua khác đã có test:

| Cuộc đua | Test |
|---|---|
| 100 người, 10 đôi; hai đơn khóa hai SKU ngược thứ tự không deadlock | `StockReservationConcurrencyIT` |
| Tám tab đặt cùng một giỏ: một đơn; số đơn cùng lúc vượt cỡ connection pool | `CheckoutConcurrencyIT` |
| Hủy đơn chờ ở tab này trong lúc đặt lại cùng giỏ ở tab kia không deadlock (REV-06) | `OrderCancellationIT` |
| Admin giảm kho trong lúc khách mua | `StockAdjustmentConcurrencyIT` |
| Webhook gửi trùng, gửi đồng thời; cùng `Idempotency-Key` gửi song song | `StripeWebhookIT`, `IdempotencyIT` |

Test đua chỉ có giá trị khi nó **đỏ lúc bỏ phần sửa đi**; kiểm việc đó trước khi mở PR ([reviews](reviews/README.md)).

## 4. Dữ liệu test

- Dựng dữ liệu bằng chính domain và adapter (`Product.draft(...)`, `addColorway`, `publish`, `products.save`) thay cho fixture SQL dài; riêng E2E dùng `support/fixtures.sql`.
- Mỗi integration test tự dọn dữ liệu (transaction rollback hoặc truncate), không phụ thuộc thứ tự chạy.
- Thời gian: unit test dùng `Clock.fixed`; IT lùi giờ của dữ liệu trong DB.
- Stripe: dùng **test mode** + Stripe CLI (`stripe trigger payment_intent.succeeded`) cho test thủ công; integration test thì giả lập webhook đã ký bằng secret test.

## 5. Kịch bản E2E (Playwright)

Nằm ở [`e2e/`](../e2e), chạy mỗi PR (workflow `e2e`), không cần tài khoản Stripe. `playwright.config.ts` tự dựng PostgreSQL trống, kho ảnh SeaweedFS, backend (jar), frontend (bản production) ở cổng riêng; `support/fixtures.sql` nạp dữ liệu viết tay, cố định. Đã có: E2E-01 (bản COD), E2E-02, E2E-03, E2E-04 và E2E-05 (bản cổng giả), E2E-06, E2E-08, E2E-09, E2E-10, `account.spec.ts` (WEB-12: đăng ký, tải lại trang, nhiều tab, đăng xuất).

Thanh toán thẻ trong E2E (M4 plan D-11): backend chạy cổng giả, bản build web có publishable key giả nên vẫn chọn được "Thẻ", nhưng trang nhập thẻ thấy `provider: FAKE` thì không dựng form Stripe. Phần Stripe làm thì [`support/payments.ts`](../e2e/support/payments.ts) làm thay: mở lần thử thanh toán như trang nhập thẻ, rồi gửi webhook `payment_intent.succeeded` / `payment_failed` ký bằng `STRIPE_WEBHOOK_SECRET` của lượt chạy. Đổi trạng thái đơn, trừ kho, hoàn tiền vẫn là code thật. Bản nhập thẻ thật của E2E-01 (`4242…`) và E2E-04 (`4000 0000 0000 0002`) chạy tay với Stripe test mode trước khi phát hành.

Tài khoản nhân viên trong E2E (QA-04): không có API nâng quyền, nên [`support/staff.ts`](../e2e/support/staff.ts) đăng ký như khách, đổi `role` trong DB của lượt chạy rồi đăng nhập trên web.

Quy ước để không chập chờn:
- Không chờ theo giây, chỉ chờ theo trạng thái (`expect(...).toBeVisible()`). ESLint bắt lỗi quên `await`.
- Không tự chạy lại (`retries: 0`): test lúc đỏ lúc xanh là lỗi phải sửa.
- Tìm phần tử theo vai trò và tên như người dùng thấy. Đừng tìm bằng chữ trần: Next giữ trang trước (ẩn) trong DOM nên dễ trúng hai chỗ.
- Test dùng chung một DB nên chạy lần lượt; mỗi test có SKU riêng nếu kiểm số tồn kho.


| ID | Kịch bản | Yêu cầu phủ |
|---|---|---|
| E2E-01 | Guest: Home → PLP Men Shoes → lọc size 42 + màu đen → PDP → chọn size → Add to Bag → Checkout → thẻ test `4242…` → trang xác nhận. CI chạy bản COD, bản thẻ chạy tay trước khi phát hành (M4 plan D-11) | SRCH, CART, CHK |
| E2E-02 | PDP: size hết hàng không chọn được; colorway sold out → nút bị khóa | CAT-05 |
| E2E-03 | Member: đăng nhập, giỏ guest được gộp, dùng địa chỉ đã lưu | CART-04, ACC |
| E2E-04 | Thanh toán thất bại (thẻ test bị từ chối) → đơn vẫn `PENDING_PAYMENT`, cho thử lại | CHK |
| E2E-05 | Member hủy đơn đã thanh toán → trạng thái `CANCELLED`, tồn kho trả lại | ORD-06 |
| E2E-06 | Khách mở PLP (vào cache) → admin tạo sản phẩm, màu, tải ảnh, size, nhập kho, publish trên web → khách tải lại PLP thấy ngay, mở ra có ảnh, thêm vào giỏ được | ADM-01..03, WEB-15 |
| E2E-07 | ⏳ M7 (WEB-23): kiểm tra a11y (axe) trên PLP, PDP, Cart, Checkout | NFR-A11Y-01 |
| E2E-08 | Khách đặt đơn COD → staff lọc, mở đơn, chuẩn bị hàng, gửi đi (mã vận đơn), xác nhận đã giao trên web → khách thấy "Đã giao hàng"; staff không vào được phần sản phẩm | ORD-10, WEB-16 |
| E2E-09 | Hai tab: tab B ở bước thanh toán, tab A đổi size cùng giá → tóm tắt tab B cập nhật không cần tải lại, đơn ra đúng size đang hiện | REV-07 (U-1, U-3) |
| E2E-10 | Đặt đơn thẻ → hàng rời giỏ → "Đổi cách thanh toán" → đơn thẻ hủy, hàng về giỏ, checkout giữ địa chỉ vừa gõ → đặt lại COD; đôi giày bán đúng một lần | REV-07 (Q-1, B-7, U-7) |
| E2E-11 | Tiếp E2E-01, mở email COD trong trình duyệt chưa có cookie, bấm link, kiểm tra mã đơn điền sẵn và thông tin đã che | QA-05, NOTI-01, ORD-13 |
| E2E-12 | Tìm “giay chay bo”, lọc Trắng theo số đếm, lưu và mở lại đúng AERO2 | QA-05, WEB-17, WISH-01 |

Mailpit riêng của E2E chỉ mở trên loopback (SMTP 11225, API 18225). Test tìm thư theo địa chỉ riêng từng lượt. Chạy `pnpm exec playwright test guest-checkout search.spec` từ `e2e/`. Trình duyệt đọc thư không dùng cookie cấp cho trình duyệt mua hàng.

## 6. Load test (k6)

Chạy tay vào staging, số đo ở [perf/staging-k6.md](perf/staging-k6.md).

| Kịch bản | Tải | Ngưỡng pass |
|---|---|---|
| [`catalog.js`](../load-tests/catalog.js) — danh sách và chi tiết | 100 RPS mỗi loại | p95 < 300 ms, không lỗi |
| [`checkout.js`](../load-tests/checkout.js) — khách vãng lai và thành viên | 20 đơn mỗi giây | p95 < 800 ms, không lỗi |
| `drop.js` ⏳ M8 | Spike 2.000 RPS trong 5' | Lỗi (không tính 429) < 1%, hệ thống không sập |

"Nhiều người tranh vài đôi cuối, 0 oversell" là test tự động ở mục 3, không phải k6.

## 7. Cổng chất lượng trong CI

| Kiểm tra | Ngưỡng fail |
|---|---|
| Unit + integration test | Bất kỳ test fail |
| JaCoCo coverage (unit + IT gộp) | < 80% |
| PIT (domain) | < 80% |
| ArchUnit | Vi phạm bất kỳ |
| Spotless, ESLint, Prettier, `tsc` | Bất kỳ lỗi nào |
| `openapi.json` khớp code | File cũ |
| Trivy quét image (chỉ trên `main`) | CVE High/Critical đã có bản sửa |
| Playwright E2E | Fail |
| Lighthouse CI (PLP, PDP) ⏳ M6, WEB-18 | Performance < 85, SEO < 95 |

## 8. Definition of Done (cho mỗi story)

- [ ] Acceptance criteria (Given–When–Then) đều có test tự động và pass.
- [ ] Code đã review (tự review bằng checklist [G1.10](file:///D:/LearningSE/Lessons/gd1-cong-cu/10-code-review.md) nếu làm một mình, hoặc nhờ AI review có kiểm soát).
- [ ] CI xanh, coverage không giảm.
- [ ] API thay đổi → OpenAPI cập nhật; quyết định lớn → ADR.
- [ ] Log/metric cho luồng mới (nếu có).
- [ ] Tài liệu trong `docs/` đã cập nhật (ma trận truy vết ở [02](02-srs.md#8-ma-trận-truy-vết-mẫu)).
- [ ] Đã deploy lên staging và tự kiểm tra trên trình duyệt.
