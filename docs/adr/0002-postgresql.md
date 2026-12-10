# ADR-0002: PostgreSQL làm CSDL chính

- Trạng thái: Accepted
- Ngày: 2026-12-10
- Liên quan: NFR-CONS-01, FR-SRCH-02, [05-database-design](../05-database-design.md)

## Bối cảnh
- Đơn hàng và tồn kho cần ACID, row-level lock, CHECK constraint.
- Sản phẩm có thuộc tính động theo loại (sport, bestFor, width…) — OBS-05, OBS-21.
- Có nhiều dịch vụ Postgres free tier (Neon, Supabase).

## Các lựa chọn đã cân nhắc
1. **MySQL** — (+) phổ biến; (−) JSON và index biểu thức/GIN kém linh hoạt hơn, không có partial index.
2. **MongoDB** — (+) schema linh hoạt cho catalog; (−) transaction nhiều document kém tự nhiên cho order/inventory, mất lợi thế học SQL.
3. **PostgreSQL** — ACID, JSONB + GIN, array, partial/expression index, `FOR UPDATE SKIP LOCKED`, full-text cơ bản.

## Quyết định
PostgreSQL 16 cho toàn bộ dữ liệu giao dịch. Thuộc tính động lưu `jsonb`. Migration bằng Flyway. Test bằng Testcontainers (không H2).

## Hệ quả
- (+) Một công nghệ cho cả catalog lẫn giao dịch ở MVP.
- (+) `SKIP LOCKED` dùng được cho job và outbox relay.
- (−) Faceted search nhiều chiều sẽ chậm dần → đã dự kiến thêm OpenSearch ở M6 (TD-01).
