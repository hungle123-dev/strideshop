# Spike giữ hàng bằng UPDATE có điều kiện (INV-01)

| | |
|---|---|
| **Câu hỏi** | Cách giữ hàng chọn ở [ADR-0005](../adr/0005-inventory-reservation.md) (một câu `UPDATE … WHERE on_hand - reserved >= :qty`, khoá SKU theo thứ tự tăng dần) có thật sự không bán lố và không deadlock khi nhiều người mua cùng lúc không? |
| **Kết luận** | **Có.** Giữ nguyên thiết kế cho checkout (M3). |
| **Test** | [`StockReservationConcurrencyIT`](../../backend/src/test/java/com/strideshop/inventory/infrastructure/adapter/StockReservationConcurrencyIT.java) — chạy trong mọi `./mvnw verify` và CI |
| **Môi trường đo** | PostgreSQL 16 (Testcontainers, Docker Desktop), Windows 11, JDK 26, 20 luồng CPU, pool Hikari mặc định 10 kết nối. Ngày 2026-12-11 |

## 1. Cách làm

```sql
UPDATE inventory.stock_item
SET reserved = reserved + :qty, version = version + 1
WHERE sku_id = :skuId AND on_hand - reserved >= :qty;   -- 0 dòng = không đủ hàng
```

- Mỗi dòng đơn một câu như trên, cả đơn trong **một transaction** (`ReserveStockService`). Dòng được gộp theo SKU và sắp tăng dần (`Reservation.getLines`, trước REV-04 là `StockReserver.mergeAndSort`) trước khi update.
- Có dòng trả 0 → thử nốt các dòng còn lại để báo đủ mọi dòng thiếu → ném `StockShortageException` → rollback cả đơn.
- `CHECK (on_hand - reserved >= 0)` chặn ở DB nếu có đường ghi nào quên điều kiện.

## 2. Kết quả

| Kịch bản | Kỳ vọng | Kết quả | Thời gian (cả lượt) |
|---|---|---|---|
| 100 virtual thread cùng mua 1 đôi, SKU còn 10 (lặp 3 lần) | Đúng 10 thành công, 90 báo thiếu, `reserved = 10`, 10 dòng `inventory_movement` | ✅ cả 3 lần | 93–167 ms |
| 100 đơn 2 dòng, nửa đơn A→B, nửa B→A | Không deadlock, mọi đơn thành công, `reserved` mỗi SKU = 100 | ✅ | 420–447 ms |
| Đơn có 1 dòng đủ, 1 dòng thiếu | Báo đúng dòng thiếu; dòng đủ không bị giữ, không có movement | ✅ | — |
| `UPDATE reserved` vượt `on_hand` không kèm điều kiện | DB từ chối (`ck_stock_item_available`) | ✅ | — |
| Gọi `tryReserve` ngoài transaction | Bị từ chối (`Propagation.MANDATORY`) | ✅ | — |

**Đối chứng:** tạm bỏ bước sắp SKU rồi chạy lại kịch bản A→B / B→A → PostgreSQL báo `ERROR: deadlock detected` ngay. Bước sắp xếp là thứ chống deadlock, và test bắt được nếu ai đó bỏ nó.

Thời gian chỉ để tham khảo: đo trên máy dev, gồm cả chờ pool 10 kết nối (100 luồng xếp hàng). Mỗi đơn khoảng 1–4 ms. Chưa phải load test.

## 3. Hệ quả cho M3

- Checkout gọi `ReserveStockUseCase` trong transaction tạo đơn; thêm bảng `reservation` (hết hạn, job release `FOR UPDATE SKIP LOCKED`) theo ADR-0005.
- SKU "hot" (Drop, M8) mọi request xếp hàng trên một dòng; khi cần mới tính Redis (docs/05 §5).
- Ghi tồn kho bằng JPA (`StockItemPersistenceAdapter.save`) đọc rồi ghi trong một transaction có `@Version`; câu giữ hàng cũng tăng `version`, nên nếu có reservation chen vào giữa lúc đọc và lúc ghi thì bị optimistic lock từ chối. Domain `StockItem` chưa mang `version`, nên luồng admin "xem rồi sửa" qua hai request vẫn có thể ghi đè `reserved`: M5 phải đổi thao tác admin thành câu cộng/trừ `on_hand` có điều kiện (giống câu giữ hàng), không ghi đè cả dòng.
