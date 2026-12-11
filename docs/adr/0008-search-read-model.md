# ADR-0008: PLP là module `search` đọc thẳng bảng catalog + inventory (read model SQL)

- Trạng thái: Accepted
- Ngày: 2026-12-11
- Liên quan: CAT-05, CAT-06, quyết định D-3 trong [M1 plan](../sprints/m1-plan.md#2-quyết-định-cần-chốt-đầu-m1), [05 §1, §4](../05-database-design.md), TD-01

## Bối cảnh
- PLP lọc theo "size còn hàng" (FR-SRCH-02, 02 §5.2): một câu truy vấn phải đọc cả `catalog.sku` và `inventory.stock_item`.
- 05 §1: mỗi module chỉ đọc/ghi bảng của mình, module khác gọi qua `application`. Gọi `GetAvailabilityUseCase` cho từng colorway rồi lọc trong Java thì không phân trang và đếm tổng được.
- M6 cần facet count và tìm full-text: lúc đó PLP chuyển sang OpenSearch, index được cập nhật bằng event.

## Các lựa chọn đã cân nhắc
1. **PLP trong `catalog`, adapter đọc thêm bảng `inventory`** — (+) ít file nhất. (−) catalog đọc lén bảng của inventory, vi phạm bị giấu trong code catalog; M6 phải gỡ ra khỏi catalog.
2. **Bảng read model riêng (`search.product_card`) cập nhật bằng event** — (+) đúng nguyên tắc sở hữu dữ liệu, truy vấn đơn giản. (−) cần event + đồng bộ + xử lý lệch dữ liệu ngay từ M1, quá sớm khi chưa có event bus.
3. **Module `search` chỉ đọc, SQL thẳng trên bảng của catalog + inventory** — (+) một câu SQL, phân trang/đếm/lọc tồn kho đúng; ngoại lệ được gom và ghi tên ở một chỗ; port `ProductListingReadPort` giữ nguyên khi M6 đổi sang OpenSearch. (−) `search` phụ thuộc schema của hai module khác: đổi cột ở đó có thể làm hỏng PLP (IT `ProductSearchIT` bắt được).

## Quyết định
Chọn (3).
- `search` là module read model: `application/{dto,port,service}`, `infrastructure/{adapter,restapi}`; chưa có aggregate, `domain` chỉ có exception.
- Chỉ `search/infrastructure/adapter/ProductListingJdbcAdapter` được đọc `catalog.*` và `inventory.*`; **không ghi** bảng nào. Không module nào khác được JOIN chéo schema.
- `search` chưa phải bounded context đầy đủ: chưa có dữ liệu riêng. Thành bounded context ở M6 khi có index riêng (OpenSearch) nạp bằng event.

## Hệ quả
(+) PLP đúng một câu SQL, đo được và tối ưu được (docs/perf/plp-query.md). M6 chỉ thay adapter.
(−) Đổi schema `catalog`/`inventory` phải chạy `ProductSearchIT`; quy tắc "giá hiệu lực", "badge NEW 30 ngày" bị lặp trong SQL/`search` (có test giữ `NEW_BADGE_PERIOD` bằng của catalog).
Xem lại khi: cần facet count (FR-SRCH-06), tìm full-text (FR-SRCH-05), hoặc p95 PLP ở DB > 100 ms.
