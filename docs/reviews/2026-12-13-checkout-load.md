# Review 2026-12-13 — đo tải đặt đơn

| | |
|---|---|
| **Phạm vi** | `POST /api/v1/checkout/orders` khi nhiều người đặt cùng lúc, và `Idempotency-Key` từ frontend tới filter |
| **Cách review** | Đo tải bằng `docs/perf/checkout.mjs` (chuẩn bị REL-04), rồi đọc lại toàn bộ luồng đặt đơn |
| **Kết quả** | 5 lỗi. Lỗi 1 và 2 đã tái hiện; lỗi 3 và 5 thấy khi đọc code, tái hiện bằng unit test; lỗi 4 là cấu hình. Sửa ở **REV-03** ([m3-plan](../sprints/m3-plan.md#rev-03--sửa-sau-khi-đo-tải-đặt-đơn-3-sp-)) |
| **Lúc review, test đang** | Xanh hết. Không test nào bắt được các lỗi dưới đây |

Mức: 🔴 mất tiền / sai dữ liệu / sập hệ thống, 🟠 lỗi 500 hoặc trả sai, 🟡 cấu hình / quy ước.

---

## 1. 🔴 Nhiều đơn cùng lúc làm treo cả backend

**Story gây ra**: ORD-06 (TD-10: xóa giỏ sau commit qua event).

**Kịch bản**:
1. Pool có 10 kết nối. 10 khách bấm "Đặt hàng" cùng lúc, mỗi transaction cầm một kết nối.
2. Đơn commit xong, `OrderEventsListener` (`AFTER_COMMIT`) chạy **trên cùng thread**. Lúc này Spring chưa trả kết nối của transaction vừa commit.
3. Listener có `REQUIRES_NEW` nên xin kết nối thứ hai. Cả 10 kết nối đang bị 10 thread như vậy giữ: tất cả chờ nhau.
4. Sau 30 giây HikariCP báo hết giờ. Virtual thread không giới hạn số request, nên hàng trăm request khác xếp hàng phía sau và lỗi theo.

**Đo được trước khi sửa**: máy vừa khởi động, 20 đơn/giây: p50 khoảng 90 giây, hàng trăm lỗi 500. 50 đơn cùng lúc: 25–35 đơn lỗi, hơn 40 giỏ không được xóa. Không bán quá tồn.

**Vì sao lọt**: `CheckoutConcurrencyIT` cho 20 người mua 5 đôi. Chỉ 5 người đi hết đường thành công, ít hơn cỡ pool, nên không bao giờ cần quá 10 kết nối. Đơn **thẻ** cũng dính, vì `REQUIRES_NEW` xin kết nối trước cả khi listener xét loại đơn.

**Bài học**: mỗi thread chỉ được cầm một kết nối. Mở transaction thứ hai khi cái đầu chưa trả là deadlock trên pool ([G4.06](file:///D:/LearningSE/Lessons/gd4-backend/06-transaction.md)). Tăng cỡ pool chỉ dời ngưỡng.

**Sửa**: thêm `@Async` cho hai listener (`AsyncConfig` bật `@EnableAsync`). Thread của đơn trả kết nối ngay; listener chạy trên thread khác và chỉ cần một kết nối.
- **Không** đặt giới hạn số việc cùng lúc cho executor: chạm giới hạn thì thread gọi phải chờ, mà nó đang giữ kết nối, tức lỗi cũ quay lại.
- `requestId` được chép sang thread mới để log vẫn lần theo được request.
- Giỏ giờ được xóa sau khi response trả về, nên trang xác nhận COD cũng đọc lại giỏ (trước chỉ đơn thẻ `PAID`).

**Test chặn**: `CheckoutConcurrencyIT.moreBuyersThanPooledConnections_everyOrderIsPlaced_andEveryCartEmptied`: số người mua gấp 5 lần cỡ pool, tất cả phải thành công. **Chạy với code cũ: đỏ**, đúng lỗi `total=10, active=10`.

**Đo lại sau khi sửa** (Windows 11, JDK 26, PostgreSQL 16 trong Docker, cổng thanh toán giả, 35.632 SKU, 1 lần chạy):

| Phép đo | Lỗi | p50 | p95 | p99 | max |
|---|---|---|---|---|---|
| 20 đơn/giây, vừa khởi động, 1.200 đơn | 0 | 37 ms | 59 ms | 73 ms | 113 ms |
| 20 đơn/giây, cùng một SKU, 1.200 đơn | 0 | 32 ms | 51 ms | 69 ms | 140 ms |
| 50 đơn cùng lúc (COD) | 0 | 294 ms | – | – | 358 ms |
| 200 đơn cùng lúc (COD) | 0 | 1.220 ms | – | – | 1.536 ms |

Tất cả giỏ COD được xóa; tồn kho khớp với đơn.

**Còn lại**: app tắt đúng lúc listener đang chạy thì giỏ không được xóa và không gửi xác nhận, đơn vẫn đúng. Đã thử `spring.task.execution.shutdown.await-termination` nhưng bỏ: log lúc tắt cho thấy JPA bị đóng trước executor, nên chờ cũng không ghi được. Giải quyết bằng outbox (TD-02, M6).

---

## 2. 🟠 Sửa giỏ rồi đặt lại, nhận kết quả của giỏ cũ

**Story gây ra**: WEB-10.

**Kịch bản**:
1. Khách đặt đơn, server xử lý xong nhưng mất mạng trước khi nhận trả lời. Frontend giữ key để bấm lại an toàn.
2. Khách thêm một đôi vào giỏ rồi đặt lại, không sửa form.
3. Body đặt đơn không chứa giỏ, nên body vẫn y hệt, frontend gửi **key cũ**. Server trả lại kết quả của lần trước.

Đã tái hiện ở API: đặt khi chưa có giỏ → 409 `CART_EMPTY`; giỏ có 3 món rồi gửi lại cùng key → vẫn 409 đó, `Idempotent-Replayed: true`.

**Hậu quả**: khách tưởng đã đặt món vừa thêm, hoặc bị báo lỗi của giỏ cũ. Không có đơn trùng.

**Vì sao lọt**: docs/06 đã ghi "client phải sinh key mới sau khi sửa giỏ", nhưng test frontend chỉ kiểm "body khác → key khác".

**Bài học**: dấu hiệu "cùng một lượt" phải gồm **mọi đầu vào** quyết định kết quả, kể cả thứ server tự đọc (giỏ theo cookie).

**Sửa**: `cart/lib/cart-revision.ts` giữ một mã đổi mỗi khi khách sửa giỏ, dùng chung mọi tab; key gắn với body **và** mã này. Server tự xóa giỏ thì mã không đổi, nên mất mạng rồi bấm lại vẫn ra đúng đơn cũ.

**Test chặn**: `use-place-order.test.tsx` (mất mạng → thêm hàng → đặt lại: key mới), `idempotency-key.test.ts`, `cart-revision.test.ts`.

---

## 3. 🟠 Đơn đã đặt xong mà khách nhận 500

**Story gây ra**: ORD-04.

**Kịch bản**: đơn đã commit, rồi câu `UPDATE` lưu response vào `common.idempotency_key` lỗi (mất kết nối, pool hết). Exception bay ra khỏi filter, khách nhận 500. Gửi lại thì nhận 409 `REQUEST_IN_PROGRESS` vì key kẹt.

**Bài học**: việc phụ chạy sau khi việc chính đã commit thì không được đổi câu trả lời của việc chính.

**Sửa**: lỗi lúc lưu chỉ ghi log `idempotency.complete.failed`, khách vẫn nhận 201. Tương tự khi xóa key lỗi: khách nhận lỗi gốc. Key kẹt tới 24 giờ là phần còn lại, ghi ở TD-14.

**Test chặn**: `IdempotencyFilterTest.responseCannotBeStored_clientStillGetsIt_andTheKeyStaysTaken`, `keyCannotBeReleased_clientStillGetsTheOriginalError`.

---

## 4. 🟡 Connection pool dùng cấu hình mặc định

**Vấn đề**: không chỗ nào khai báo pool. Mặc định chờ kết nối tới 30 giây: khi quá tải khách chờ nửa phút rồi vẫn lỗi, và request chờ làm hàng đợi dài thêm.

**Sửa**: `application.yml` khai báo `maximum-pool-size` (10, đổi bằng `DB_POOL_SIZE`) và `connection-timeout` 5 giây.

---

## 5. 🟡 Bấm "Thêm vào giỏ" liên tục, số trên mini-cart sai

**Story gây ra**: CART-02.

**Kịch bản**: giỏ có 1 món, khách bấm hai lần liền (nút không khóa khi đang gửi), số hiện 3. Lượt thứ hai thành công trước, server báo 2. Rồi lượt đầu bị từ chối, code trả số về "số đã nhớ" lúc nó bắt đầu, tức là 1. Giỏ thật có 2 món. Trường hợp thứ hai: cả hai thành công nhưng response của lượt đầu về sau, số 2 ghi đè số 3.

**Hậu quả**: số hiện sai tới lần tải lại sau. Giỏ trên server vẫn đúng.

**Vì sao lọt**: test chỉ bấm một lần.

**Bài học**: "nhớ số cũ rồi trả lại" chỉ đúng khi một lượt chạy một mình. Nhiều lượt chồng nhau thì hoàn tác **phần của mình**, rồi hỏi lại server khi lượt cuối xong.

**Sửa**: `onError` trừ lại đúng số lượng đã cộng; `onSettled` của lượt cuối cùng đọc lại giỏ (`isMutating === 1`). Đổi lại, mỗi đợt bấm thêm một lần gọi `GET /cart/count`.

**Test chặn**: `use-cart.test.tsx`, nhóm "bấm liên tục (REV-03)". **Chạy với code cũ: đỏ cả hai.**
