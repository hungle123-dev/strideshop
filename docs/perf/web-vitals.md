# Web Vitals — mốc M2 (REL-03)

> Số đo đầu tiên của frontend, làm mốc cho [NFR-PERF-03](../02-srs.md) (LCP < 2,5 s, CLS < 0,1, INP < 200 ms trên mobile 4G) và [NFR-SEO-01](../02-srs.md) (Lighthouse SEO ≥ 95). **Chưa chặn CI**: gate Lighthouse CI chưa xếp vào mốc nào (kế hoạch M5 không có), theo dõi ở [TD-27](../13-roadmap-backlog.md#5-nợ-kỹ-thuật-tech-debt-register).

## 1. Cách đo

| | |
|---|---|
| Công cụ | Lighthouse 12.8.2 (CLI), Microsoft Edge headless |
| Cấu hình | Mặc định của Lighthouse: mobile, throttling *simulate* (RTT 150 ms, ~1,6 Mbps, CPU chậm 4×) |
| Bản chạy | `pnpm build && pnpm start` (production, không phải `pnpm dev`), backend `local` trên cùng máy, DB seed 1.500 sản phẩm |
| Trang | PLP `/categories/men-shoes` (895 sản phẩm, 24 thẻ), PDP `/products/zen-strike-1156/SX010560`, Home `/` |
| Lặp | 3 lần mỗi trang, lấy trung vị; cache server đã ấm (đã mở trang một lần trước khi đo) |

Chạy lại:

```bash
cd frontend
API_INTERNAL_URL=http://localhost:8080 pnpm build && pnpm start   # cổng 3000
npx lighthouse http://localhost:3000/categories/men-shoes --only-categories=performance,accessibility,best-practices,seo
```

## 2. Kết quả (trung vị 3 lần, 2026-12-11, sau WEB-09)

| Trang | Performance | Accessibility | Best practices | SEO | LCP | FCP | TBT | CLS |
|---|---|---|---|---|---|---|---|---|
| PLP | 85 | 100 | 100 | 92 | 4,18 s | 1,37 s | 68 ms | 0 |
| PDP | 89 | 100 | 100 | 92 | 3,78 s | 1,37 s | 55 ms | 0 |
| Home | 87 | 100 | 100 | 100 | 3,93 s | 1,67 s | 45 ms | 0 |

Lần đo trước WEB-09 (cấu trúc cũ, URL cũ): PLP 88 / LCP 3,81 s, PDP 88 / 3,92 s, Home 87 / 3,92 s — chênh lệch nằm trong dao động giữa các lần chạy (PLP lần 3 sau WEB-09 cũng 88 / 3,79 s).

INP không đo được bằng Lighthouse (cần tương tác thật); TBT thấp (< 100 ms) là dấu hiệu tốt cho INP. Đo INP bằng `web-vitals` ở trình duyệt thật khi có RUM (M5).

So với NFR-PERF-03:

| Chỉ số | Mục tiêu | M2 | |
|---|---|---|---|
| LCP | < 2,5 s | 3,8–4,2 s | ❌ chưa đạt |
| CLS | < 0,1 | 0 | ✅ |
| INP | < 200 ms | chưa đo (TBT 45–68 ms) | — |
| Lighthouse SEO | ≥ 95 | 92 (PLP, PDP), 100 (Home) | ❌ xem §3.2 |

## 3. Phân tích

### 3.1. LCP ~3,9 s

Phần tử LCP ở cả PLP và PDP là **ảnh sản phẩm đầu tiên** (đã `preload` + `fetchPriority="high"`). Chia nhỏ LCP của PLP (lần đo trước WEB-09, lần 2):

| Pha | Thời gian | % |
|---|---|---|
| TTFB | 0,46 s | 12% |
| Load delay (từ HTML tới lúc bắt đầu tải ảnh) | 0,94 s | 24% |
| Load time (tải ảnh) | 0,69 s | 18% |
| Render delay (ảnh tải xong tới lúc vẽ) | 1,74 s | 46% |

- Render delay lớn nhất: ảnh `fill` nằm trong vùng stream sau `<Suspense>` và được vẽ sau khi CSS + JS chính chạy xong trên CPU chậm 4×.
- Ảnh seed là SVG phục vụ từ dev server (`localhost:3000/seed-img`, WEB-08), khác origin khi đo ở cổng 3001 — không đại diện cho ảnh thật qua CDN.
- Việc cho M5 (gate NFR-PERF-03): đo lại với ảnh thật qua CDN, xem phần nào của PLP/PDP có thể prerender ngoài Suspense, giảm JS client ở trang danh sách.

### 3.2. SEO 92: thiếu meta description trong `<head>`

Next.js 16 **stream metadata**: với trình duyệt chạy JS, `<meta name="description">` được gửi sau, trong `<body>`; với bot chỉ đọc HTML (Bingbot, Facebook…) metadata vẫn nằm trong `<head>`. Lighthouse chỉ xét `<head>` nên báo thiếu. Kiểm tra bằng `curl`:

| User-Agent | `description` nằm trong `<head>` |
|---|---|
| `Mozilla/5.0 Chrome/140` | Không (vị trí ~28 KB, sau `</head>`) |
| `bingbot/2.0` | Có |

Home đạt 100 vì metadata tĩnh. Quyết định ở M5 khi bật gate: chấp nhận (Googlebot chạy JS) hoặc đặt `htmlLimitedBots` trong `next.config.ts` để mọi UA nhận metadata trong `<head>` (đổi lại TTFB chậm hơn).

### 3.3. Accessibility

Lần đo đầu PLP được 98: thẻ sản phẩm là `h3` nhưng trang không có `h2` (`heading-order`). Đã thêm `h2` ẩn "Danh sách sản phẩm" ở REL-03 → 100.

## WEB-18 · Kiểm tra trong PR

Job `guest-journeys` so sánh base và head của PR. Khi có thay đổi dưới `frontend/`, sau khi khởi động bản production và nạp fixture, chạy Lighthouse CI năm lần trên mỗi URL trong [cấu hình](../../e2e/.lighthouserc.json). Mỗi trang phải có HTTP thành công và trung vị Performance ≥ 85. Báo cáo lưu trong artifact `lighthouse`. Chạy lại với Chrome cài sẵn và `CHECK_LIGHTHOUSE=1 pnpm test` từ `e2e/`.

Đây là phép đo hồi quy trên fixture cố định. Kích thước catalog, máy chạy và mạng khác số liệu staging. Cần dữ liệu người dùng thật để kết luận INP.
