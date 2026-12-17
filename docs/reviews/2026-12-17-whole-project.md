# Review 2026-12-17 — toàn dự án sau v0.6.0

Đọc lại cả code và tài liệu trước khi vào M6. Sửa ở **REV-06**. Hai lỗi thật ở mục 1 và 2; phần còn lại là code thừa và tài liệu tả khác code.

## 1. Hủy đơn chờ đúng lúc đặt lại cùng giỏ: deadlock, khách nhận 500

**Kịch bản.** An có đơn thẻ đang chờ trả. Tab 1 bấm hủy đơn, cùng lúc tab 2 đặt lại từ cùng giỏ. Cả hai cùng phải đóng đơn cũ.

| | Khóa trước | Rồi chờ |
|---|---|---|
| `PendingOrderCloser` (hủy, hết hạn) | thanh toán cũ | dòng tồn kho |
| `OrderPlacer` (đặt lại) | dòng tồn kho | thanh toán cũ |

PostgreSQL hủy một bên, client nhận 500. Job hết hạn chạy đúng lúc khách đặt lại cũng gặp.

**Vì sao test không bắt.** Từng đường đều có test đua, nhưng mỗi test chỉ chạy một đường với chính nó. Không test nào chạy **hai đường khác nhau** trên cùng một đơn. Đây là ca số 2 trong danh sách hay lặp lại ("nối hai thao tác thì thứ tự chung không còn") ở dạng mới: hai luồng nằm ở hai class.

**Sửa.** `PendingOrderCloser` khóa tồn kho trước khi đụng tới thanh toán. Thứ tự của mọi đường ghi thành bảng ở [05 §5](../05-database-design.md#5-concurrency-cho-tồn-kho-trái-tim-của-hệ-thống).

**Không làm:** đổi deadlock thành 409 ở `GlobalExceptionHandler`. Response 4xx bị lưu theo `Idempotency-Key`, khách gửi lại sẽ nhận mãi lỗi cũ; 500 thì nhả key.

**Test chặn.** `OrderCancellationIT.Races.cancelWhileTheCartIsPlacedAgain_doesNotDeadlock`, `PendingOrderCloserTest.locksStockBeforeThePayment`. Bỏ dòng khóa thì test đầu đỏ với `deadlock detected`.

## 2. "Bán chạy" không đếm đơn thật

**Kịch bản.** Sắp xếp `top_sellers` (FR-SRCH-03, Must) đọc `catalog.colorway.sold_count`. Cột này chỉ có seed ghi; đặt bao nhiêu đơn cũng không đổi. Sản phẩm admin tạo mãi mãi đứng cuối.

**Vì sao test không bắt.** Test của danh sách tự ghi `sold_count` bằng SQL rồi kiểm thứ tự, nên chỉ chứng minh câu `ORDER BY` đúng. Không test nào đi từ đặt đơn tới con số. Comment trong entity lại nói "ordering cộng", nên người đọc tin là đã có.

**Sửa.** `SalesCountListener` cộng khi đơn COD được đặt hoặc đơn thẻ được trả, trừ khi đơn đã bán bị hủy; chạy sau commit nên không làm chậm hay làm hỏng đơn. Ghi bằng một câu `UPDATE` cộng dồn, không đụng `version` của sản phẩm (admin đang sửa không bị 409 vì có người mua).

**Chấp nhận.** App tắt ngay sau khi đơn commit thì mất lượt đếm đó, như các việc sau commit khác (TD-02), hết khi có outbox ở M6. Đơn đặt trước bản này không được đếm bù. Trả hàng sẽ trừ ở RET-01 (M6b).

**Test chặn.** `RecordSalesServiceIT`, `SalesCountListenerTest`, `OrderCancellationIT` (đặt rồi hủy, số bán về như cũ).

## 3. Code thừa

| Chỗ | Xử lý |
|---|---|
| `refundAfterCommit` và cách hỏi trạng thái hoàn tiền viết lại ở bốn service | Gom vào `OrderRefunds` |
| `TransitionOrderService` tự tìm đơn, tự đọc mã đơn | Dùng `OrderAccess.openForStaff` đã có |
| Record `PaymentRecorder.Confirmed` mang mã đơn không ai đọc | Trả thẳng `PaymentConfirmation` |
| `Colorway.removeBadge` chỉ test gọi; một test của `Reservation` không kiểm gì | Xóa |
| 13 `export` ở frontend không file nào khác dùng | Bỏ `export`, hoặc xóa |

Cố ý giữ: `PromoCode`, `requestReturn`/`markReturned`, `promotionExcluded` chưa có API gọi tới nhưng là phần domain của M6b, đã có test.

## 4. Tài liệu khác code

Tài liệu thiết kế viết trước code vẫn tả thứ chưa có như đã có (Redis, worker, OpenAPI viết tay, wishlist, rate limit), và tả bản cũ của thứ đã đổi (luồng đặt đơn, `StockItem.reserve`). Đã sửa 00, 02–09, 11, 13–15, 17; thứ chưa làm đánh dấu ⏳ kèm mốc.

Bài học:
- Tên class trong tài liệu nên là link tới file: xóa class thì link hỏng, script kiểm link thấy ngay. Tên viết trần thì không ai biết.
- Thứ chưa làm phải ghi mốc ngay lúc viết. "Sẽ có" mà không ghi thì ba tháng sau đọc như "đang có".
