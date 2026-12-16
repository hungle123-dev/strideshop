# 09 — Chiến lược kiểm thử

| | |
|---|---|
| **Đọc trước** | [G5.01 Unit test](file:///D:/LearningSE/Lessons/gd5-kiem-thu/01-unit-test.md), [G5.02 TDD](file:///D:/LearningSE/Lessons/gd5-kiem-thu/02-tdd.md), [G5.03 Testcontainers](file:///D:/LearningSE/Lessons/gd5-kiem-thu/03-integration-test.md), [G5.04 E2E/contract/load](file:///D:/LearningSE/Lessons/gd5-kiem-thu/04-e2e-contract-load.md), [G5.05 Chất lượng code](file:///D:/LearningSE/Lessons/gd5-kiem-thu/05-chat-luong-code.md), [G5.06 Test plan](file:///D:/LearningSE/Lessons/gd5-kiem-thu/06-test-plan.md) |

## 1. Test pyramid

```
                 ▲   E2E (Playwright)              ~10 kịch bản luồng chính      chậm, đắt
                ▲▲▲  Contract / API (MockMvc, RestAssured)  mỗi endpoint
              ▲▲▲▲▲▲ Integration (Testcontainers: Postgres, Redis)  repository, transaction, concurrency
          ▲▲▲▲▲▲▲▲▲▲ Unit (JUnit 6 + AssertJ)  domain, pricing, state machine     nhanh, nhiều
   + Load test (k6) + Architecture test (ArchUnit) + Static analysis (SpotBugs/Sonar)
```

| Tầng | Phạm vi | Công cụ | Mục tiêu |
|---|---|---|---|
| Unit | `domain`, `application` (mock port) | JUnit 6, AssertJ, Mockito | Chạy < 10 s toàn bộ; coverage ≥ 80% |
| Integration | `infrastructure`, query, locking, Flyway | `@DataJpaTest` + Testcontainers | DB **thật**, không H2 |
| API | Controller + security + error format | `@WebMvcTest`/`@SpringBootTest` + MockMvc | Mỗi mã lỗi trong [06](06-api-design.md) có test |
| Architecture | Luật phụ thuộc module | ArchUnit / Spring Modulith | Không vi phạm |
| E2E | Luồng người dùng | Playwright | Guest checkout, member checkout, hủy đơn, admin tạo sản phẩm |
| Load | Hiệu năng, concurrency | k6 | NFR-PERF, NFR-CONS-01 |
| Mutation | Chất lượng test domain | PIT (job CI `mutation`) | Mutation score ≥ 80% ([báo cáo M0](perf/m0-mutation-report.md)) |

## 2. TDD cho phần lõi

Áp dụng TDD (red → green → refactor) **bắt buộc** cho: `StockItem`, `Reservation`, `OrderStatus`, `PricingRule`, `Money`, `PromoCode`. Ví dụ chuỗi test cho `StockItem`:

```java
class StockItemTest {
  @Test void reserve_reducesAvailable() {
    var s = StockItem.of(sku, 5);
    s.reserve(2);
    assertThat(s.available()).isEqualTo(3);
  }
  @Test void reserve_moreThanAvailable_throws() {
    var s = StockItem.of(sku, 1);
    assertThatThrownBy(() -> s.reserve(2)).isInstanceOf(InsufficientStockException.class);
  }
  @Test void commit_reducesOnHandAndReserved() { /* on_hand 5, reserve 2, commit 2 → on_hand 3, reserved 0 */ }
  @Test void release_cannotGoBelowZero() { /* … */ }
  @ParameterizedTest @ValueSource(ints = {0, -1}) void reserve_nonPositive_throws(int q) { /* … */ }
}
```

## 3. Test concurrency (quan trọng nhất)

```java
@SpringBootTest @Testcontainers
class CheckoutConcurrencyIT {
  @Test
  void hundredBuyers_tenPairs_noOversell() throws Exception {
    givenStock("TC3189-42", 10);
    int buyers = 100;
    var pool = Executors.newVirtualThreadPerTaskExecutor();
    var start = new CountDownLatch(1);
    var results = IntStream.range(0, buyers).mapToObj(i -> pool.submit(() -> {
      start.await();
      return tryReserve("TC3189-42", 1);           // mỗi buyer 1 giỏ riêng
    })).toList();
    start.countDown();                              // thả cùng lúc

    long success = results.stream().filter(f -> get(f)).count();
    assertThat(success).isEqualTo(10);
    assertThat(stock("TC3189-42").available()).isZero();
    assertThat(stock("TC3189-42").reserved()).isEqualTo(10);
  }
}
```

Thêm test: hai đơn khóa hai SKU theo thứ tự ngược nhau không deadlock; webhook gửi 2 lần chỉ commit 1 lần; cùng `Idempotency-Key` gửi song song chỉ tạo 1 đơn.

## 4. Dữ liệu test

- **Test Data Builder** (`aProduct().withColorway("TC3189").withSizes("40","41","42").inStock(5).build()`) thay cho fixture SQL dài.
- Mỗi integration test tự dọn dữ liệu (transaction rollback hoặc truncate), không phụ thuộc thứ tự chạy.
- Dùng `Clock` cố định để test hết hạn reservation.
- Stripe: dùng **test mode** + Stripe CLI (`stripe trigger payment_intent.succeeded`) cho test thủ công; integration test thì giả lập webhook đã ký bằng secret test.

## 5. Kịch bản E2E (Playwright)

Nằm ở [`e2e/`](../e2e), chạy mỗi PR (workflow `e2e`), không cần tài khoản Stripe. `playwright.config.ts` tự dựng PostgreSQL trống, kho ảnh SeaweedFS, backend (jar), frontend (bản production) ở cổng riêng; `support/fixtures.sql` nạp dữ liệu viết tay, cố định. Đã có: E2E-01 (bản COD), E2E-02, E2E-03, E2E-04 và E2E-05 (bản cổng giả), E2E-06, E2E-08, `account.spec.ts` (WEB-12: đăng ký, tải lại trang, nhiều tab, đăng xuất).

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
| E2E-07 | Kiểm tra a11y (axe) trên PLP, PDP, Cart, Checkout | NFR-A11Y-01 |
| E2E-08 | Khách đặt đơn COD → staff lọc, mở đơn, chuẩn bị hàng, gửi đi (mã vận đơn), xác nhận đã giao trên web → khách thấy "Đã giao hàng"; staff không vào được phần sản phẩm | ORD-10, WEB-16 |

## 6. Load test (k6)

| Kịch bản | Tải | Ngưỡng pass |
|---|---|---|
| `browse.js` — 80% PLP, 20% PDP | Ramp 0 → 100 VU trong 2', giữ 5' | p95 < 300 ms, lỗi < 0.5% |
| `checkout.js` | 20 RPS đặt hàng | p95 < 800 ms |
| `last-pair.js` | 500 VU cùng mua 10 đôi | Đúng 10 thành công, 0 oversell (kiểm tra SQL sau test) |
| `drop.js` (M8) | Spike 2.000 RPS trong 5' | Lỗi (không tính 429) < 1%, hệ thống không sập |

## 7. Cổng chất lượng trong CI

| Kiểm tra | Ngưỡng fail |
|---|---|
| Unit + integration test | Bất kỳ test fail |
| JaCoCo coverage (domain + application) | < 80% |
| ArchUnit | Vi phạm bất kỳ |
| Checkstyle / Spotless, ESLint / Prettier | Lỗi format |
| SpotBugs / SonarCloud | Bug/Vulnerability mới mức High |
| Dependency scan | CVE High/Critical |
| Playwright E2E (trên staging hoặc docker compose) | Fail |
| Lighthouse CI (PLP, PDP) | Performance < 85, SEO < 95 |

## 8. Definition of Done (cho mỗi story)

- [ ] Acceptance criteria (Given–When–Then) đều có test tự động và pass.
- [ ] Code đã review (tự review bằng checklist [G1.10](file:///D:/LearningSE/Lessons/gd1-cong-cu/10-code-review.md) nếu làm một mình, hoặc nhờ AI review có kiểm soát).
- [ ] CI xanh, coverage không giảm.
- [ ] API thay đổi → OpenAPI cập nhật; quyết định lớn → ADR.
- [ ] Log/metric cho luồng mới (nếu có).
- [ ] Tài liệu trong `docs/` đã cập nhật (ma trận truy vết ở [02](02-srs.md#8-ma-trận-truy-vết-mẫu)).
- [ ] Đã deploy lên staging và tự kiểm tra trên trình duyệt.
