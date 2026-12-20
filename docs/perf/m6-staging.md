# Kiểm chứng M6 trên staging

Ngày 20/12/2026, backend digest 55738af2e3b3…, sau WISH-01 và trước CAT-09, 1.502 sản phẩm. k6 2.4.0 chạy từ máy phát triển qua HTTPS.

Sau khi API trả 201 cho đơn COD giả SS-2026-001507, gửi SIGKILL cho container backend. Docker báo dừng sau 319 ms, chưa có thư. Khởi động lại cùng container. Sau 17 giây health đã xanh, Mailpit có một thư, link chứa đúng mã đơn và API tra cứu trả đúng đơn với số điện thoại được che. Chưa xác định khi dừng event đã tới RabbitMQ hay vẫn ở outbox.

| Kịch bản | Tốc độ | p50 | p95 | p99 |
|---|---:|---:|---:|---:|
| Danh sách | 100 req/s | 58,06 ms | 105,26 ms | 251,34 ms |
| Chi tiết | 100 req/s | 49,8 ms | 68,54 ms | 96,54 ms |
| Chờ cả danh sách và facet | 50 cặp/s | 62 ms | 156,04 ms | 500 ms |
| Gợi ý | 100 req/s | 48,69 ms | 69,78 ms | 154,43 ms |

Catalog có một lỗi danh sách lúc làm nóng. Các cửa sổ đo 60 giây đều không có lỗi hoặc lượt bỏ. Script search đạt 12.000/12.000 kiểm tra, thời gian cặp tính tới khi nhận cả hai phản hồi. Chỉ đo đọc, không chạy lại bài ghi hàng loạt.

```bash
docker run --rm -v "$PWD/load-tests:/t:ro" -e BASE_URL=https://stride.hungalo.cv grafana/k6:2.4.0 run /t/catalog.js
docker run --rm -v "$PWD/load-tests:/t:ro" -e BASE_URL=https://stride.hungalo.cv grafana/k6:2.4.0 run /t/search.js
```

[Lighthouse CI](https://github.com/hungle123-dev/strideshop/actions/runs/50593065308) đo trên runner với fixture E2E. PLP 65, 86, 85, 90, 86 và PDP 82, 93, 89, 88, 93. Trung vị lần lượt 86 và 89.
