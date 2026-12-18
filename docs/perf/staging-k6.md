# k6 trên staging: xem sản phẩm và đặt đơn (PERF-04)

| | |
|---|---|
| **Câu hỏi** | Trên máy chủ thật, qua internet, có đạt NFR-PERF-01 (danh sách, chi tiết p95 < 300 ms ở 100 RPS) và NFR-PERF-02 (đặt đơn p95 < 800 ms ở 20 RPS) không? |
| **Kết luận** | **Đạt cả hai**, 0 request lỗi. Danh sách 142 ms, chi tiết 95 ms, đặt đơn 127 ms |
| **Script** | [catalog.js](../../load-tests/catalog.js), [checkout.js](../../load-tests/checkout.js): nhịp gửi cố định, làm nóng 15 giây không tính, đo 60 giây |
| **Staging** | Azure `B2als_v2` (2 vCPU, 4 GB) ở Singapore, mọi thứ trên một máy; 1.500 sản phẩm; backend `sha256:365d3671…` |
| **Nơi gửi** | Máy dev ở Việt Nam, k6 2.4.0, đi qua Cloudflare. 2026-12-17 |

Thời gian đo từ phía khách nên **gồm cả mạng**: mở kết nối TCP tới Cloudflare khoảng 50 ms, còn k6 dùng lại kết nối nên mỗi request chịu khoảng một vòng mạng.

## 1. Kết quả

| Phép đo | n | Lỗi | p50 | p95 | p99 | max | Mục tiêu p95 | p95 ở máy dev |
|---|---|---|---|---|---|---|---|---|
| Danh sách, 100 RPS | 6.001 | 0 | 56 ms | **142 ms** | 242 ms | 565 ms | 300 ms | 7,8 ms |
| Chi tiết, 100 RPS | 6.000 | 0 | 50 ms | **95 ms** | 162 ms | 402 ms | 300 ms | 5,1 ms |
| Đặt đơn, 20 RPS | 1.200 | 0 | 75 ms | **127 ms** | 232 ms | 359 ms | 800 ms | 25,4 ms |
| – khách vãng lai | 600 | 0 | 71 ms | 119 ms | 216 ms | 359 ms | 800 ms | 17,1 ms |
| – thành viên | 600 | 0 | 79 ms | 133 ms | 232 ms | 350 ms | 800 ms | 28,9 ms |

- "Máy dev" là cùng script, chạy với `docker-compose.stack.yml` trong cùng một máy, gần như không có mạng.
- Đơn của thành viên chậm hơn vãng lai khoảng 8 ms ở p50, một phần vì đơn thẻ của họ nặng hơn (§3). Đây là lần đầu đo phần này ([checkout.md §4](checkout.md#4-đo-lại-sau-m4-rel-05) để lại).
- Một nửa số đơn là COD, một nửa thẻ. Staging dùng Stripe test mode chứ không phải cổng giả, nhưng đặt đơn không gọi Stripe nên số đo không có thời gian của Stripe; thời gian đó ở [checkout.md §2](checkout.md#2-thời-gian-gọi-stripe-báo-riêng).
- Lượt đo danh sách, chi tiết đầu tiên cũng đạt (146 ms và 135 ms, 0 lỗi) nhưng k6 bỏ lỡ 32 trên 12.000 lượt gửi vì chuẩn bị quá ít người dùng ảo. Tăng lên 200 rồi đo lại; bảng trên là lượt thứ hai.

## 2. Máy chủ lúc đo

| | Backend (CPU, 100% = 1 nhân) | PostgreSQL (CPU) |
|---|---|---|
| Danh sách, 100 RPS | 20–60% | 30–80% |
| Chi tiết, 100 RPS | 20–65% | 12–15% |
| Đặt đơn, 20 RPS | 10–115% | tới 22% |

Lấy mẫu vài giây một lần bằng `docker stats`, chỉ để biết cỡ. Danh sách tốn PostgreSQL nhất, vì mỗi lần vừa đếm vừa lấy trang. Trước lượt đặt đơn, đăng ký 100 tài khoản làm backend dùng khoảng 75% một nhân: BCrypt cố ý tốn CPU.

## 3. Đúng số sau khi đo

1.501 đơn mới gồm cả làm nóng. 751 đơn COD làm `on_hand` giảm đúng 751. Đơn thẻ không ai trả tiền:

| Đơn thẻ | Số đơn | Đang giữ |
|---|---|---|
| Vãng lai, chờ trả | 375 | 375 chiếc |
| Thành viên, chờ trả | 50 | 375 chiếc |
| Thành viên, đã bị đơn sau thay thế | 325 | 0, đã nhả |

Đơn thẻ chưa trả thì giỏ vẫn còn, nên mỗi lần cùng thành viên đặt lại, đơn mới thay đơn cũ và gom thêm một món ([17 chương 13](../17-usecase-walkthrough.md#chương-13-khi-việc-trả-tiền-trục-trặc)). Vì vậy đơn thẻ của thành viên có 1–8 dòng và kèm việc hủy đơn cũ: số đo của thành viên nặng hơn đơn một món của khách vãng lai.

Cộng các lượt giữ còn hiệu lực theo từng SKU thì khớp `stock_item.reserved` ở mọi SKU. Không SKU nào `on_hand < reserved`, log không có dòng `ERROR`.

## 4. Chưa trả lời được

- Chỉ đo tới mức mục tiêu, **chưa tìm mức chịu tải tối đa**.
- Mỗi phép đo 60 giây, một nơi gửi. Chưa đo chạy lâu hay nhiều nơi cùng lúc.
- Đo API, chưa đo trang web (NFR-PERF-03, [web-vitals.md](web-vitals.md)).

## 5. Cách đo lại

`checkout.js` **ghi thật** khoảng 1.500 đơn và 100 tài khoản. Trên staging, chạy `bash scripts/backup.sh` trước; muốn bỏ dữ liệu đo thì khôi phục theo [runbook §6](../runbooks/staging.md#6-backup-và-khôi-phục).

```bash
docker run --rm -v "$PWD/load-tests:/t:ro" -e BASE_URL=https://stride.hungalo.cv grafana/k6:2.4.0 run /t/catalog.js
docker run --rm -v "$PWD/load-tests:/t:ro" -e BASE_URL=https://stride.hungalo.cv grafana/k6:2.4.0 run /t/checkout.js
```

Trên Git Bash của Windows: thêm `MSYS_NO_PATHCONV=1` ở đầu và dùng `$(pwd -W)` thay `$PWD`. Đo ở máy dev: bật `docker-compose.stack.yml`, thêm `--network strideshop-stack_default`, `BASE_URL=http://nginx`. k6 thoát với mã lỗi khi không đạt ngưỡng.
