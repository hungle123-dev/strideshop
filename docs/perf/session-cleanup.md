# Dọn giỏ vãng lai và phiên cũ: đo truy vấn của job đêm (CART-06)

| | |
|---|---|
| **Câu hỏi** | Job CART-06 mỗi đêm chọn giỏ vãng lai không đổi gì quá 30 ngày và phiên đăng nhập đã kết thúc quá 30 ngày, rồi xóa theo lô 500. Cần index nào để mỗi lô không quá chậm, và index nào thì không đáng? |
| **Kết luận** | **Thêm** `ix_refresh_token_session_id` (V25): không có nó, xóa 500 phiên mất **82 giây** vì khóa ngoại `ON DELETE CASCADE` quét cả bảng token cho từng phiên; có nó còn **50–80 ms**. **Không thêm** index cho `cart.updated_at` hay `session.expires_at`: chọn lô quét cả bảng chỉ 30–40 ms, chạy một lần mỗi đêm, trong khi hai cột này đổi ở mọi lần sửa giỏ / đổi token, và index trên chúng làm PostgreSQL mất HOT update cho mọi lần ghi đó |
| **Dữ liệu** | Database tạm (container `postgres:16-alpine` riêng, xóa sau khi đo), schema `cart` và `identity` chép từ DB dev bằng `pg_dump --schema-only` ở V24. 200.000 giỏ (90% vãng lai, lần đổi cuối rải đều 120 ngày; 135.222 giỏ quá hạn), mỗi giỏ một dòng hàng; 5.000 tài khoản, 100.000 phiên rải 180 ngày (một phần ba đăng xuất sau 1 giờ; 80.771 phiên kết thúc quá 30 ngày), mỗi phiên 20 refresh token: **2 triệu token**, bảng 256 MB |
| **SQL đo** | [session-cleanup.sql](session-cleanup.sql): sinh dữ liệu, `EXPLAIN (ANALYZE, BUFFERS)` chọn lô đầu và một lô giữa (con trỏ), xóa một lô phiên và một lô giỏ (trong transaction rồi `ROLLBACK`), tạo index V25 rồi đo lại lô phiên |
| **Môi trường** | PostgreSQL 16 (Docker Desktop), Windows 11, cấu hình mặc định. 2026-12-16 |

Tái hiện (database tạm, **không** chạy trên DB dev hay DB thật):

```bash
docker run -d --name perf-pg -e POSTGRES_PASSWORD=perf -e POSTGRES_DB=perf postgres:16-alpine
docker exec strideshop-postgres-1 pg_dump -U app -d strideshop --schema-only --no-owner --no-privileges \
  -n cart -n identity | docker exec -i perf-pg psql -q -U postgres -d perf
docker exec -i perf-pg psql -U postgres -d perf < docs/perf/session-cleanup.sql
docker rm -f perf-pg
```

(Schema chép từ DB đã ở V25 thì đã có index: bỏ dòng `CREATE INDEX` trong file, hoặc `DROP INDEX` trước khi đo phần "trước".)

## Kết quả

| Truy vấn | Kế hoạch | Thời gian | Buffer |
|---|---|---|---|
| Q1 lô giỏ đầu tiên | Parallel Seq Scan + top-N heapsort | 40,9 ms | 1.754 |
| Q2 lô giỏ giữa chừng (con trỏ `(updated_at, id) >`) | như trên | 30,5 ms | 1.725 |
| Q4 xóa 500 giỏ + dòng hàng | khóa chính giỏ; dòng hàng theo `pk_cart_line (cart_id, position)` | 146 ms (61 ms ở trigger khóa ngoại) | |
| **Q3 xóa 500 phiên + token, chưa có V25** | Seq Scan `refresh_token` cho mỗi phiên | **82.337 ms** (82.311 ms ở trigger `fk_refresh_token_session`) | |
| **Q3 sau V25** | Index Scan `ix_refresh_token_session_id` | **81 ms lần đầu, 48 ms lần sau** (27–41 ms ở trigger) | |

- **Phiên**: 80.771 phiên quá hạn = 162 lô. Không có V25 là khoảng 3,7 giờ mỗi đêm và khóa dòng suốt thời gian đó; có V25 khoảng 10 giây. Tạo index trên 2 triệu token mất 3 giây, cỡ 16 MB. `session_id` không bao giờ đổi sau khi ghi, nên index chỉ tốn lúc thêm token (mỗi lần đổi token một dòng), không ảnh hưởng HOT update của `used_at`.
- **Giỏ**: 135.222 giỏ = 271 lô × ~35 ms quét ≈ 10 giây cho lần dọn đầu tiên (job dừng ở 200 lô, phần còn lại để đêm sau); những đêm sau chỉ còn giỏ của một ngày. Index một phần `(updated_at, id) WHERE customer_id IS NULL` sẽ đưa mỗi lô về dưới 1 ms, nhưng `updated_at` đổi ở mọi lần thêm / sửa / xóa món: mọi lần sửa giỏ phải ghi thêm index và không còn HOT update. Đổi chi phí ở đường nóng lấy vài giây ban đêm là không đáng.
- **Chọn phiên** quét 100.000 dòng mất 13–29 ms; cùng lý do (`expires_at` đổi mỗi lần đổi token) nên không index.
