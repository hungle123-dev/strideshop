# Review — các case sai đã gặp

Mỗi lần deep review một file. Ghi **cái sai** chứ không chỉ cái đã sửa: kịch bản cụ thể làm hỏng, vì sao test lúc đó không bắt, bài học nào đã bỏ sót, sửa ra sao, test nào giờ chặn nó. Đây là tư liệu để nói lại (phỏng vấn, demo), và là danh sách kiểm khi viết code cùng loại lần sau.

| Lần | Phạm vi | Story sửa | Số case |
|---|---|---|---|
| [2026-12-12 — ORD-07 + ARCH-01](2026-12-12-ord07-arch01.md) | Job hết hạn, đơn thay thế, module `payment` | REV-02 | 9 + 4 tự phát hiện |
| [2026-12-13 — đo tải đặt đơn](2026-12-13-checkout-load.md) | Đặt đơn khi nhiều người cùng lúc, `Idempotency-Key`, số trên mini-cart | REV-03 | 5 |
| [2026-12-15 — M4](2026-12-15-m4.md) | Cả M4: phiên, quên mật khẩu, gộp giỏ, hủy đơn, staff, sổ địa chỉ, web | REV-05 (M5) | 3 + 4 ghi nhận |
| [2026-12-17 — toàn dự án](2026-12-17-whole-project.md) | Code và tài liệu sau `v0.6.0` | REV-06 | 2, cùng dọn code và docs |
| [2026-12-18 — luồng và kỹ thuật](2026-12-18-flow-and-tech.md) | Mọi trang shop và admin, outbox và RabbitMQ, ranh giới transaction; đối chiếu 19 bài toán với cơ chế giải; E2E và 7 kịch bản thăm dò | REV-07 | 15 luồng + 10 kỹ thuật + 7 bất đồng bộ + 6 quyết định |

Lần trước đó (cuối Sprint 11) ghi ở [m3-plan REV-01](../sprints/m3-plan.md#rev-01--sửa-sau-deep-review-3-sp-): gọi Stripe trong transaction đặt đơn (ngược G4.06), tên thương hiệu thật trong seed, FR-CAT-05 chưa chặn ở API.

## Các loại lỗi hay lặp lại

Tổng hợp từ các lần review, để soát trước khi mở PR:

1. **Kiểm tra rồi mới ghi, mà hai bước ở hai transaction** (check-then-act): đọc "chưa có" ngoài transaction rồi ghi trong transaction khác. Hai request song song cùng thấy "chưa có". Chặn bằng ràng buộc DB (unique), không bằng code.
2. **Thứ tự khóa**: mỗi thao tác tự khóa đúng thứ tự, nhưng **nối hai thao tác** trong một transaction thì thứ tự chung không còn. Ngoài ra, thứ tự đọc từ DB không phải thứ tự đã lưu. Hai **luồng khác nhau** (hủy đơn, đặt lại) chạm cùng một đơn cũng phải cùng thứ tự: xem bảng ở [05 §5](../05-database-design.md#5-concurrency-cho-tồn-kho-trái-tim-của-hệ-thống).
3. **Đọc hai bảng ở READ COMMITTED**: giữa hai câu SELECT, transaction khác có thể commit. Trạng thái "không thể xảy ra" (đơn chờ mà thanh toán đã trả) thật ra là một cuộc đua bình thường, phải trả kết quả nghiệp vụ, không được ném lỗi 500.
4. **Job theo lô `ORDER BY … LIMIT`**: phần tử không xử lý được vẫn đứng đầu lô, lần chạy nào cũng gặp lại nó.
5. **Snapshot cũ làm khóa idempotency**: khóa tính từ dữ liệu đã cũ có thể trùng một thao tác đã kết thúc, và bên kia trả lại đúng kết quả cũ đó.
6. **Cấu hình đổi giữa chừng** (đổi cổng thanh toán): dữ liệu cũ thuộc cấu hình cũ. Gặp nó phải để lại cho người xem, không được làm hỏng cả luồng.
7. **Test dựng dữ liệu "đẹp"** (đã sắp sẵn, chạy tuần tự) nên không bao giờ thấy lỗi thứ tự hay lỗi đua. Muốn biết test có giá trị không: tắt phần sửa đi, test phải đỏ.
8. **Tách PR mà không kiểm trạng thái giữa**: mỗi PR xanh riêng chưa đủ, `main` sau từng PR cũng không được tệ hơn trước. Migration gộp nhiều việc dễ đem một ràng buộc vào trước code cần nó.
9. **Một request cần hai kết nối DB**: mở transaction thứ hai khi transaction đầu chưa trả kết nối (listener `AFTER_COMMIT` + `REQUIRES_NEW` cùng thread). Chạy ít người thì không thấy; số request cùng lúc bằng cỡ pool là treo cả app.
10. **Test đồng thời ít hơn cỡ connection pool hoặc toàn đường lỗi**: 20 người mua 5 đôi thì chỉ 5 đơn đi hết đường thành công. Phải có test mà số lượt **thành công** cùng lúc vượt cỡ pool.
11. **Test tự dựng luôn kết quả cần kiểm**: ghi sẵn `sold_count` bằng SQL rồi kiểm thứ tự sắp xếp thì không bao giờ biết chẳng ai ghi cột đó. Mỗi cột phải có ít nhất một test đi từ hành động của người dùng tới nó.
