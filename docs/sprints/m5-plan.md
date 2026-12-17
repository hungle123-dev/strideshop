# Kế hoạch M5 — Triển khai và quản trị

| | |
|---|---|
| **Mục tiêu M5** | Có **staging trên internet**: HTTPS, sau basic auth, mỗi lần gộp vào `main` tự build image, quét, deploy và kiểm tra; rollback được. Admin quản lý catalog, ảnh, tồn kho trên web; staff xử lý đơn trên web. Đo k6 cho NFR-PERF-01/02 trên staging |
| **Lịch** | **4 sprint** × 2 tuần (Sprint 17–20, ~25 giờ/sprint). Roadmap ghi 2 sprint; xem Q-1 |
| **Velocity dùng để lập kế hoạch** | 15–16 SP/sprint. M4 làm 69 SP trong 4 sprint (17 SP/sprint), nhưng M5 nhiều việc hạ tầng lần đầu làm, khó ước lượng hơn |
| **Phiên bản** | backend `0.6.0-SNAPSHOT`, frontend `0.6.0` → tag `v0.6.0` khi xong M5 |
| **Trạng thái** | ✅ **Xong** (2026-12-17), đủ 66 SP lõi, phát hành `v0.6.0`. Phần co giãn (TD-15, TD-19, TD-23) chuyển sang M6. Đầu vào: [review M4](../reviews/2026-12-15-m4.md), [retro M4](m4-plan.md#9-retro-m4), nợ kỹ thuật hẹn M5 ở [13 §5](../13-roadmap-backlog.md#5-nợ-kỹ-thuật-tech-debt-register), [10 DevOps](../10-devops.md) |

## 1. Tiêu chí hoàn thành M5 (Exit criteria)

- [x] Staging có URL HTTPS, các trang web nằm sau basic auth (API bảo vệ bằng JWT như hiện tại, D-7). Cookie phiên có `Secure`; trang chạy trên HTTPS nên `navigator.locks` hoạt động ([review M4](../reviews/2026-12-15-m4.md) R-2).
- [x] Gộp vào `main` → build image backend, frontend **một lần** → quét (Trivy) → deploy staging → smoke test, không ai bấm tay. Image không chứa secret.
- [x] Rollback về bản trước trong ≤ 5 phút, đã diễn tập và ghi lại (NFR-OPS-01, phần staging).
- [x] Không còn lỗ hổng High/Critical trong image, hoặc có ghi rõ vì sao chấp nhận (NFR-SEC-02, phần image).
- [x] Admin tạo, sửa, ẩn được danh mục (qua API, TD-29), sản phẩm, phối màu, SKU, ảnh (FR-ADM-01). Sản phẩm vừa publish hiện ở danh sách sản phẩm mà không cần deploy (E2E-06).
- [x] Admin nhập, điều chỉnh tồn kho; mỗi thay đổi ghi vào sổ kho kèm ai, khi nào, bao nhiêu, lý do (FR-ADM-02). Điều chỉnh cùng lúc với đặt đơn **không bao giờ** làm `on_hand − reserved < 0`, có test vượt cỡ pool.
- [x] Staff xem, lọc, chuyển trạng thái và hủy đơn trên web (Q-2 của M4).
- [x] Tài khoản `ADMIN` đầu tiên tạo được mà không phải sửa DB tay (R-1).
- [x] Giỏ vãng lai quá 30 ngày và phiên đăng nhập đã kết thúc được dọn bằng job (DISC-01, TD-20).
- [x] k6 trên staging: NFR-PERF-01 (danh sách, chi tiết sản phẩm) và NFR-PERF-02 (đặt đơn, có cả đơn của thành viên), ghi ở `docs/perf/`.
- [x] Có metrics và một kiểm tra còn sống từ bên ngoài cho staging (retro M3, NFR-AVAIL-01 bắt đầu đếm).
- [x] E2E-01..06 xanh trong CI; CI xanh, JaCoCo ≥ 80%, PIT domain ≥ 80%; tag `v0.6.0`, CHANGELOG, retro M5.

## 2. Cần chốt đầu M5

### 2.1. Phạm vi và lựa chọn của chủ dự án

Chủ dự án đã chốt cả năm câu ngày 2026-12-15 (✅ = phương án đã chọn).

| # | Câu hỏi | Đã chốt | Phương án khác (không chọn) |
|---|---|---|---|
| Q-1 | Toàn bộ việc gắn M5 (roadmap, SRS, nợ hẹn M5) là khoảng **80 SP**, hơn 5 sprint. Roadmap ghi 2. Bớt gì? | ✅ **4 sprint (66 SP)**. Dời sang M6: trả hàng cả đơn FR-ORD-10 (8 SP), TD-09 trang 404 trả mã 200 (2 SP, làm cùng SEO). TD-15 và TD-19 + TD-23 là phần co giãn | (a) 5 sprint, giữ hết. (b) 3 sprint: thêm việc bỏ màn hình catalog cho admin, admin dùng API qua Swagger, chỉ làm màn hình đơn cho staff |
| Q-2 | Staging chạy ở đâu? Quyết định chi phí hằng tháng, lượng việc vận hành, và độ gần với bài G6.04 | ✅ **Một VPS nhỏ** chạy Docker Compose: nginx (HTTPS bằng Let's Encrypt qua certbot, basic auth, Mailpit theo Q-5), backend, frontend, PostgreSQL, backup DB hằng ngày ra object storage. Rẻ nhất, và tự làm phần vận hành nên học được nhiều nhất. Chọn nginx thay Caddy: phổ biến hơn khi đi làm, tự cấu hình TLS và header proxy là phần đáng học; đổi lại INF-10 thêm 1 SP cho certbot và tự gia hạn chứng chỉ | (a) PaaS (Render, Fly.io, Railway) + Postgres có quản lý (Neon, Supabase) như [10 §2](../10-devops.md#2-môi-trường): ít việc vận hành; gói miễn phí hay ngủ hoặc giới hạn, khó đo k6 cho đúng. (b) AWS như bài G6.04 (ECS Fargate, RDS, ALB): giống thật nhất, đắt nhất. *Kiểm lại giá lúc chọn* |
| Q-3 | Ảnh admin tải lên lưu ở đâu? | ✅ **Object storage kiểu S3** sau một port `ImageStoragePort`: SeaweedFS (S3 API) trong compose ở máy dev và trong test, Cloudflare R2 ở staging/prod; chỉ đổi cấu hình (endpoint, bucket, key), không đổi code. Không dùng MinIO vì bản cộng đồng đã ngừng phát triển tích cực từ 2025. Trình duyệt tải thẳng lên bằng presigned URL, backend không giữ file. Backend giữ stateless (NFR-SCAL-01) | Thư mục trên đĩa của server (volume): đơn giản nhất, nhưng chạy hai instance hay đổi máy là mất ảnh |
| Q-4 | Màn hình admin, staff nằm ở đâu? | ✅ **Trong app Next.js hiện tại**, nhóm route `/admin` có layout riêng, server chặn theo vai trò (như `proxy.ts` chặn `/account`). Đúng với TD-03 đã ghi. Lưu xong gọi được `revalidateTag('product:…')` ngay, nên trang shop đổi liền | App riêng (`admin/`): tách hẳn bundle và deploy, nhưng thêm một image, một pipeline, và phải tự báo cho app shop xóa cache |
| Q-5 | Domain và email ở staging? | ✅ **Mua một domain rẻ**, DNS ở Cloudflare (cùng tài khoản với R2), staging ở `staging.<domain>` để certbot lấy chứng chỉ cho nginx. **Email: Mailpit chạy trên staging**, xem ở `/mail` sau basic auth của nginx. Không tốn tiền, không gửi nhầm thư, không phải cấu hình SPF/DKIM; SMTP thật để lúc lên production | SMTP có gói miễn phí, chỉ gửi tới địa chỉ cho phép: người ngoài vẫn không nhận được thư, nên kết quả gần như Mailpit mà thêm việc. Subdomain của PaaS: không dùng vì Q-2 chọn VPS |

### 2.2. Quyết định kỹ thuật

Đề xuất, đánh dấu ✅ khi chốt ở đầu story tương ứng.

| # | Câu hỏi | Đề xuất | Ghi ở |
|---|---|---|---|
| D-1 ✅ | Image backend dựng thế nào? | Dockerfile multi-stage như [10 §4](../10-devops.md#4-dockerfile-backend-multi-stage): layered jar, JRE 21, user không phải root, `HEALTHCHECK` vào `/actuator/health/liveness`. Không dùng buildpacks: Dockerfile tự viết thì thấy rõ từng layer (G6.01) | 10, INF-08 |
| D-2 ✅ | Frontend đang ghi cứng địa chỉ backend (`API_INTERNAL_URL` của rewrite) và `NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY` **lúc build**, nên không build một lần cho mọi môi trường được | Đọc địa chỉ backend lúc chạy (route handler hoặc proxy đọc env). Publishable key: server đọc env rồi đưa xuống trang, không dùng `NEXT_PUBLIC_*`. Nếu không kịp thì tạm build image riêng cho staging và ghi nợ | 07, 10, INF-08 |
| D-3 ✅ | Web và API cùng origin hay khác? | **Cùng origin**: trình duyệt chỉ thấy địa chỉ của web, `/api/v1/*` đi qua nginx tới backend. Cookie `SameSite=Strict`, path `/api/v1/auth` giữ nguyên, không cần CORS | 08, INF-10 |
| D-4 ✅ | Registry, tag | GHCR, tag theo commit SHA; deploy và rollback theo **digest**. Không dùng tag `latest` | 10, INF-09 |
| D-5 ✅ | Migration lúc deploy | Flyway chạy lúc app khởi động (như bây giờ), chỉ một instance nên không tranh nhau. Migration chỉ tiến, theo expand → contract ([10 §6](../10-devops.md#6-chiến-lược-deploy--rollback)), để rollback code không cần rollback DB | 10, INF-10 |
| D-6 ✅ | Secret ở đâu? | **Chốt ở INF-10, khác đề xuất**: secret của app chỉ nằm ở `.env` trên máy chủ (quyền 600), GitHub chỉ giữ SSH key và basic auth cho job deploy, ở repository secrets. Lý do: gói Free không cho repo private dùng Environment, và job deploy không cần biết secret của app. Đề xuất ban đầu: GitHub Environment `staging` giữ secret, deploy ghi ra file env trên máy chủ (quyền 600). Không có secret trong image, repo hay log của Actions | 08, 10, INF-10 |
| D-7 ✅ | Basic auth đặt ở đâu? | Ở nginx, **chỉ cho các trang web**, không cho `/api/v1/**`. Lý do: trình duyệt gửi `Authorization: Bearer` khi gọi API (`api-client.ts`), một header không thể vừa Basic vừa Bearer, nên basic auth trên `/api` sẽ chặn mọi request đã đăng nhập. API vẫn được bảo vệ bằng JWT và quyền như hiện tại; webhook Stripe tự kiểm chữ ký. Request từ server Next.js tới backend đi đường nội bộ, không qua basic auth | 08, INF-10 |
| D-8 ✅ | Tạo `ADMIN` đầu tiên thế nào? (R-1) | Thêm `BOOTSTRAP_STAFF_ROLE` (`STAFF` hoặc `ADMIN`, mặc định `STAFF`). Như bây giờ: email đã có tài khoản thì không đụng tới, không nâng quyền | 08, 10, REV-05 |
| D-9 ✅ | Admin sửa catalog thì PLP đổi thế nào? | Read model `search` đọc thẳng bảng catalog (ADR-0008) nên API đổi ngay. Web xóa cache bằng `revalidateTag` sau khi lưu thành công (Q-4) | 07, ADM-01, WEB-15 |
| D-10 | Điều chỉnh tồn kho cùng lúc với đặt đơn | Không bao giờ ghi đè cả dòng `stock_item` ([perf/reserve-spike.md](../perf/reserve-spike.md)). Nhập hàng là `on_hand = on_hand + :n`; giảm là `UPDATE … WHERE on_hand - reserved >= :n`, không đủ thì 409. Mỗi lần ghi một dòng `inventory_movement` trong cùng transaction | 03, 05, ADM-03 |
| D-11 ✅ | Metrics | `micrometer-registry-prometheus`, `/actuator/prometheus` **không** đi qua cổng công khai: **nginx không chuyển**. Không dùng cổng quản trị riêng: health ở cổng khác vẫn báo tốt khi cổng phục vụ khách đã nghẽn. Dashboard Grafana để M8; M5 chỉ cần số đo có sẵn khi cần điều tra (retro M3) | 10, INF-11 |
| D-12 ✅ | k6 chạy từ đâu? | Từ máy dev vào staging, chạy tay, kết quả ghi `docs/perf/`. Không chạy trong CI: tốn phút chạy và làm bẩn dữ liệu staging. Tài khoản cho đơn thành viên tạo trước khi đo, không tính giờ | 09, PERF-04 |

## 3. Tổng quan

| Sprint | Mục tiêu | Story | SP |
|---|---|---|---|
| 17 | Có image, có pipeline; trả nợ backend trước khi lên internet | REV-05, INF-08, INF-09, ORD-12, CART-06 | 16 |
| 18 | Staging chạy thật; admin catalog qua API | INF-10, ADM-01 | 17 |
| 19 | Ảnh, tồn kho, màn hình staff; theo dõi staging | INF-11, ADM-02, ADM-03, WEB-16 | 18 |
| 20 | Admin catalog trên web, đo, phát hành `v0.6.0` | WEB-15, QA-04, PERF-04, REL-06 (+ TD-15, TD-19/23 nếu kịp) | 15 (+5) |

Tổng **66 SP lõi + 5 SP co giãn** (Q-1). Sprint 18, 19 hơi quá velocity: nếu tràn thì cắt theo §8.

Thứ tự phụ thuộc:

```
REV-05 ──────────────────────────────┐
INF-08 (image) ─► INF-09 (pipeline) ──┴► INF-10 (staging) ─► INF-11 (theo dõi) ─► PERF-04 (k6) ─┐
ADM-01 (catalog API) ─┬─► ADM-02 (ảnh) ─┬─► WEB-15 (admin web) ─┐                               ├─► REL-06
                      └─► ADM-03 (kho) ──┘                       ├─► QA-04 (E2E-06) ─────────────┘
WEB-16 (staff web; API từ ORD-10, thêm chi tiết đơn) ────────────┘
ORD-12, CART-06 (độc lập)
```

Khác với roadmap và SRS:

| Thay đổi | Lý do |
|---|---|
| 2 sprint → 4 sprint | Roadmap chưa tính màn hình staff (dời từ M4, Q-2), các nợ hẹn M5 và việc làm lần đầu (image, pipeline, máy chủ) |
| Trả hàng cả đơn FR-ORD-10 → M6 (Q-1) | Cần màn hình cho cả khách và staff; M6 có email thật để báo cho khách |
| Thêm REV-05 | [Review M4](../reviews/2026-12-15-m4.md): R-1, R-2, R-3 phải xong trước khi lên internet |

---

## 4. Sprint 17 — "Có image, có pipeline"

**Sprint goal**: một lệnh dựng được image backend, frontend chạy được ở bất kỳ đâu; gộp vào `main` thì image tự build, quét và đẩy lên registry. Trong lúc đó trả các nợ backend phải xong trước khi lên internet.

### REV-05 — Sửa sau review M4 (2 SP) ✅

- R-1 (D-8): `BOOTSTRAP_STAFF_ROLE`. Test: tạo được `ADMIN`; email đã có tài khoản thì không đổi vai trò.
- R-2: `strideshop.web.cookie-secure` mặc định `true`, profile `local` và test đặt `false`. Bật `server.forward-headers-strategy` chỉ tin proxy nội bộ. Test: không đặt gì thì `Set-Cookie` có `Secure`.
- R-3: danh sách module trong `CLAUDE.md` (thêm `identity`, `payment`), kiểm docs/14.
- Đã làm: `Account.staff` nhận `STAFF`/`ADMIN`, từ chối `CUSTOMER`; email đã có tài khoản với vai trò khác thì giữ nguyên, ghi cảnh báo. Cookie `Secure` mặc định; `application-local.yml`, `application-test.yml` và E2E (`STRIDESHOP_WEB_COOKIESECURE=false`) tắt. `forward-headers-strategy: native`: Tomcat chỉ tin header từ địa chỉ nội bộ; chưa có test tự động vì test dùng MockMvc, không qua Tomcat, phần này kiểm ở smoke test staging (INF-10). docs/10 thêm `BOOTSTRAP_STAFF_ROLE`, `STRIDESHOP_WEB_COOKIESECURE`; docs/14 cập nhật cây module.

### INF-08 — Image backend, frontend (3 SP) ✅

- Chốt D-1, D-2. `backend/Dockerfile`, `frontend/Dockerfile` (multi-stage, user không phải root, `HEALTHCHECK`), `.dockerignore`.
- Compose "giống staging" ở `infra/docker/`: chạy hai image vừa build với PostgreSQL, nginx. SeaweedFS dời sang ADM-02 (chủ dự án đồng ý 2026-12-15): chưa có code dùng kho ảnh thì thêm container chỉ là chạy không.
- Acceptance: `docker compose up` từ image đã build đặt được một đơn COD; image backend dưới 300 MB; khởi động không cần mạng ra ngoài; `docker history` không có secret.
- Đã làm: `backend/Dockerfile`, `frontend/Dockerfile`, hai `.dockerignore`, `infra/docker/docker-compose.stack.yml` + `nginx/stack.conf` (cổng 8088). D-2: `STRIPE_PUBLISHABLE_KEY` đọc ở server lúc chạy (trang `/checkout`, `/checkout/payment/[n]` sau `connection()`), thay `NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY`; rewrite `/api/v1` vẫn ghi lúc build nên image để nginx chuyển `/api/v1` (D-3). docs/04 bỏ Redis, MinIO khỏi M1–M5; docs/10 §3–§4 viết lại theo file thật.
- Kết quả đo (2026-12-15): đơn COD qua nginx `201 CONFIRMED_COD`, cookie có `Secure`; `/actuator`, Swagger qua nginx trả 404; cùng image đổi `STRIPE_PUBLISHABLE_KEY` lúc chạy thì trang nhận key mới; chạy trên mạng `internal` (không ra được internet) backend vẫn healthy và seed đủ 1.500 sản phẩm; không có `.env` trong image, `docker history` không có secret; backend chạy bằng `app`, frontend bằng `node`. **Cỡ image backend: 157 MB nén (cỡ đẩy/kéo qua registry), ~313 MB giải nén** (JRE 165 MB, thư viện 90 MB, code 3,8 MB); frontend 74 MB nén. Mốc "dưới 300 MB" đạt nếu tính cỡ nén, chưa đạt nếu tính giải nén: chủ dự án chốt lúc review.
- Khác A1A (để chốt ở INF-09): A1A dựng image khách dùng từ **jar CI đã test** (`Dockerfile.stag` chép `target/*.jar`), còn D-1 build lại jar trong Docker. Dockerfile ở đây tự đủ để chạy `docker build` trên máy; INF-09 chọn giữ, hay chép jar từ job `verify` vào image như A1A. → Chốt ở INF-09: giữ build trong Docker.

### INF-09 — Pipeline build, quét, đẩy image (5 SP) ✅

- Theo [G6.02 §4](file:///D:/LearningSE/Lessons/gd6-devops/02-ci-cd.md): PR chỉ test (như bây giờ). Push lên `main` → build image **một lần** → đẩy GHCR theo SHA → smoke (chạy image, gọi `/actuator/health`) và Trivy song song.
- Trivy chặn ở High/Critical có bản sửa; mỗi ngoại lệ ghi lý do ở `.trivyignore`.
- Acceptance: một PR làm hỏng Dockerfile thì đỏ trước khi gộp (build image ở PR nhưng không đẩy); digest của image hiện ở tóm tắt job.
- Đã làm: job `image`, `smoke`, `scan` trong `backend.yml` và `frontend.yml` (không thêm workflow mới, vì `image` phải chờ test của cùng lần chạy: `needs: [verify, mutation]` ở backend, `needs: verify` ở frontend). PR: build, không đẩy. Push lên `main`: đẩy `ghcr.io/<owner>/strideshop-{backend,frontend}:sha-<commit>`, rồi smoke và Trivy song song trên digest. Smoke backend chạy image với PostgreSQL trống (Flyway chạy đủ migration), chờ `/actuator/health` `UP`, gọi `/api/v1/products`, kiểm user không phải root; frontend gọi `/robots.txt`, kiểm user. `concurrency` trên `main` không hủy lần đang chạy. `.trivyignore` trống. Trivy action ghim theo commit. docs/10 §5 viết lại theo file thật.
- D-1 với A1A: **giữ build jar trong Docker**. A1A cũng biên dịch lại (`package -DskipTests` trong job publish) chứ không lấy jar của job test; điều bảo đảm là cùng cây mã đã test, mà `needs` đã giữ điều đó. Đổi sang chép jar thì phải có Dockerfile thứ hai, và chuyển jar giữa job qua artifact.
- Lần quét đầu (2026-12-16, Trivy 0.70.0) **chặn cả hai image**: backend 12 lỗi High trong gói Alpine của base Temurin (openssl, busybox, sqlite), base mới nhất vẫn còn; frontend 35 lỗi High, tất cả trong npm đi kèm image Node, thư viện của app sạch. Sửa: `apk upgrade --no-cache` ở stage runtime cả hai image; image frontend xóa npm, corepack, yarn (lúc chạy chỉ cần `node`). Quét lại: 0. Image backend tăng 16 MB (lớp `apk upgrade`); xóa npm không làm image frontend nhỏ đi (file vẫn nằm ở lớp base), chỉ bỏ lỗ hổng.
- Image chỉ build lại khi phần của nó đổi (đường dẫn lọc của `push`), nên một commit có thể chỉ có image backend. INF-10 deploy từng image theo digest mới nhất của nó, không giả định cả hai cùng SHA.
- Job `image` ở PR #90 bắt được lỗi thật của INF-08: `frontend/public/` trống nên git không giữ, bản checkout sạch không có, `COPY /app/public` hỏng. Trên máy dev thư mục có sẵn nên mọi lần thử ở INF-08 đều qua. Sửa: Dockerfile tạo `public/` trước khi build. Từ nay thử image trên máy thì build từ `git archive` (bản sạch), không từ thư mục làm việc.
- Chưa kiểm được trên máy: đẩy GHCR, smoke và scan thật chỉ chạy sau khi gộp vào `main`. Đã chạy trên máy: actionlint (cả shellcheck) sạch; smoke bằng tay trên hai image vừa build (backend `UP` sau ~14 s, 23 migration, `/api/v1/products` 200, uid 101; frontend 200, uid 1000, không còn npm); Trivy 0 lỗi.

### ORD-12 — Mã đơn đếm theo năm (3 SP) ✅

- TD-11, phải xong trước khi chạy thật: bảng `order_number_counter(year, last)`, tăng bằng `UPDATE … RETURNING` trong transaction đặt đơn. Test đua: N đơn cùng lúc → N số liên tiếp, không trùng; sang năm mới bắt đầu lại từ 1.
- Đã làm: `V24__order_number_per_year.sql` tạo `ordering.order_number_counter(year, last_number)`, khởi tạo từ số lớn nhất đã có của từng năm, bỏ `order_number_seq`. `OrderNumberCounterAdapter` (thay `OrderNumberSequenceAdapter`) lấy số bằng một câu `INSERT … ON CONFLICT (year) DO UPDATE … RETURNING`: năm mới tự có dòng với số 1, không cần job đầu năm. `@Transactional(MANDATORY)`: gọi ngoài transaction đặt đơn thì lỗi, vì số commit riêng sẽ để lại lỗ khi đơn hỏng.
- **Thứ tự khóa** (phát hiện lúc làm): `next()` khóa dòng của năm tới hết transaction. `OrderPlacer` cũ lấy số ở bước 4, sau khi đã khóa tồn kho cho đơn cũ (BD-09, chỉ khi thay đơn) nhưng trước khi giữ hàng. Hai checkout có thể chờ nhau: một bên giữ bộ đếm chờ dòng tồn kho, bên kia giữ dòng tồn kho đó chờ bộ đếm. Sửa: bước 2 **luôn** khóa dòng tồn kho của mọi SKU sẽ đụng (giỏ + đơn cũ) rồi mới lấy số; mọi checkout khóa theo thứ tự tồn kho → bộ đếm. Đổi lại, từ lúc lấy số tới commit các checkout xếp hàng ở bộ đếm (phần đó chỉ còn giữ hàng trên dòng đã khóa, lưu đơn, trừ kho / mở thanh toán). Với một instance tới M8 là chấp nhận được; Drop ở M8 cần đo lại.
- Test: `OrderNumberCounterAdapterIT` (18:00 UTC ngày 31/12 là `SS-<năm sau>-000001`; đếm lại từ 1 khi sang năm; rollback trả lại số; 20 luồng cùng lúc ra đúng 1..20; số thứ 1.000.000 lỗi và bộ đếm không đổi; gọi ngoài transaction lỗi). `CheckoutConcurrencyIT` thêm kiểm số liên tiếp qua checkout thật: 20 người tranh 5 đôi, 15 người hết hàng rollback mà 5 đơn vẫn liền số; 50 người cùng đặt. `OrderPlacerTest`: khóa tồn kho trước khi lấy số. `OrderingSchemaIT`: ràng buộc của bảng, sequence cũ đã bỏ.
- Kiểm tay (2026-12-16): chạy câu khởi tạo của V24 trên DB dev trong transaction rồi rollback: 47 đơn, cao nhất `SS-2026-000047` → bộ đếm 2026 = 47. `./mvnw verify`: 978 unit, 366 IT xanh.

### CART-06 — Dọn giỏ vãng lai và phiên cũ (3 SP) ✅

- Job theo lô (ShedLock như job hết hạn): xóa giỏ không chủ quá 30 ngày (DISC-01), phiên đã kết thúc hoặc hết hạn quá 30 ngày cùng refresh token của nó (TD-20).
- Không xóa giỏ đang có đơn thẻ chờ trả (BD-09). Lô không xóa được phần tử đầu thì vẫn đi tiếp (loại 4 ở [reviews](../reviews/README.md#các-loại-lỗi-hay-lặp-lại)).
- Đã làm: hai job, mỗi module một (`cart.AbandonedCartCleanupJob` 03:23, `identity.EndedSessionCleanupJob` 03:43 giờ Việt Nam), ShedLock, lô 500, tối đa 200 lô một đêm. Mỗi lô một câu `DELETE` tự commit, không transaction bao cả lần chạy.
  - Giỏ: chỉ giỏ `customer_id IS NULL` có `updated_at` quá 30 ngày; giỏ của tài khoản không bao giờ bị xóa. Đọc lô theo **con trỏ** `(updated_at, id)`: giỏ được giữ hay lô xóa lỗi không làm lô sau đọc lại chúng. Câu xóa kiểm lại điều kiện, nên giỏ vừa được sửa hay vừa gộp vào tài khoản sau lúc đọc lô thì còn nguyên.
  - BD-09: `cart` khai báo port `OpenCheckoutPort`, `ordering.infrastructure.OpenCheckoutJdbcAdapter` cài đặt (đọc `ordering.orders` qua `uk_orders_pending_cart`). Không cho `cart` gọi `ordering` vì `ordering` đã gọi `cart` (vòng phụ thuộc); ghi cách làm ở docs/14 §3.
  - Phiên: kết thúc = sớm hơn giữa `revoked_at` và `expires_at`, quá 30 ngày thì xóa, token đi theo FK `ON DELETE CASCADE`. Phiên còn sống giữ mọi token (phát hiện token bị dùng lại, ADR-0003). Lô lỗi thì dừng: không có phiên nào "xóa không được", lỗi là lỗi của DB.
  - V25 `ix_refresh_token_session_id`: xóa 500 phiên trên 2 triệu token từ **82 s xuống 50–80 ms**. Không index `cart.updated_at`, `session.expires_at`: quét bảng 30–40 ms mỗi lô ban đêm, còn index trên cột đổi ở mọi lần ghi làm mất HOT update ([perf/session-cleanup.md](../perf/session-cleanup.md)).
  - IT bắt được một lỗi chỉ lộ lúc chạy: ShedLock từ chối khóa method trả `int` (lúc instance khác giữ khóa nó cần trả `null`); job phiên trả `Integer`.
- Test: `PurgeAbandonedCartsServiceTest`, `PurgeEndedSessionsServiceTest`; `AbandonedCartCleanupIT` (giỏ vãng lai cũ xóa cùng dòng hàng, giỏ mới và giỏ tài khoản ở lại; giỏ đang trả thẻ được giữ và không chặn giỏ sau nó với lô 1; nhiều giỏ cùng `updated_at`; giỏ sửa giữa lúc đọc và xóa thì ở lại; job chạy được qua ShedLock); `EndedSessionCleanupIT` (đăng xuất / hết hạn quá 30 ngày xóa cùng token; phiên sống giữ token cũ; nhiều lô; job).

---

## 5. Sprint 18 — "Staging chạy thật"

**Sprint goal**: gộp vào `main` là staging có bản mới sau vài phút; admin tạo được sản phẩm đầy đủ qua API.

### INF-10 — Staging, deploy tự động, rollback (9 SP) ✅

- Theo Q-2, Q-5 đã chốt; chốt D-3, D-5, D-6, D-7. Dựng máy chủ theo Q-2 (ghi từng bước ở docs/10 để dựng lại được), HTTPS bằng certbot và tự gia hạn, basic auth, Mailpit ở `/mail` (Q-5), backup DB hằng ngày và **thử khôi phục một lần**.
- Job `deploy-staging` sau `image`, dùng GitHub Environment `staging`: kéo đúng digest, chạy lại, smoke test qua internet: trang chủ, `/api/v1/products`, `Set-Cookie` có `Secure`, webhook đi qua được basic auth.
- Rollback: chạy lại job deploy với digest trước. Diễn tập một lần, bấm giờ.
- Stripe test mode ở staging: endpoint webhook đăng ký trong Stripe sandbox, secret riêng cho staging.
- *Cốt lõi*: chủ dự án tự viết job deploy và tự làm diễn tập rollback (G6.06).
- Đã làm (phần không cần VPS): `infra/staging/` (compose, nginx HTTPS + basic auth + `/mail`, certbot, script `init-cert`, `backup`, `restore`, `smoke`), [runbook](../runbooks/staging.md). nginx chỉ chuyển `Authorization: Bearer` vào trong, bỏ `Basic`; `upstream … resolve` để container đổi IP sau deploy không gây 502.
- Đã thử ở máy dev (2026-12-16), chứng chỉ từ máy chủ ACME thử (Pebble), kho S3 giả (SeaweedFS): lấy và gia hạn chứng chỉ, smoke 11/11, backup và khôi phục (4 giây), image hỏng bị phát hiện, rollback 19 giây kể cả smoke.
- Staging chạy thật từ 2026-12-16 ([cách dựng](../runbooks/azure-cloudflare-guide.md)). Backup hằng đêm lên R2 bật ngày 2026-12-17, khôi phục thử từ R2 khớp số dòng, 3 giây.
- Stripe test mode chạy trên staging từ 2026-12-17: trả bằng thẻ thử, webhook trả 200, đơn sang đã thanh toán.
- Job `deploy-staging` ([runbook §5](../runbooks/staging.md#5-job-deploy-staging)) chạy từ 2026-12-17: frontend tự lên staging ngay lần gộp đầu, 48 giây. Claude viết theo yêu cầu của chủ dự án, khác dự định "chủ dự án tự viết".
- Diễn tập rollback backend ngày 2026-12-17: 85 giây kể cả backup và smoke.
- Lần gộp đầu, Trivy chặn backend vì `sqlite-libs` có lỗ hổng đã có bản vá (CVE-2026-119586). `apk upgrade` trong Dockerfile không có tác dụng vì CI lấy lớp đó từ cache; nay stage cuối luôn build lại (`no-cache-filters: runtime`).

### ADM-01 — API quản trị catalog (8 SP) ✅

- `/api/v1/admin/categories`, `/products`, `/products/{id}/colorways`, `/colorways/{id}/skus`: tạo, sửa, ẩn/hiện (không xóa cứng sản phẩm đã có đơn). Chỉ `ADMIN`; thêm vào `AccessControlIT`.
- Domain `catalog` đã có aggregate từ M1; thêm hành vi sửa, đổi trạng thái `DRAFT → PUBLISHED → ARCHIVED`, kiểm mã SKU trùng.
- Hai admin sửa cùng sản phẩm → một bên 409 (`version`). SKU mới tạo luôn có `stock_item` với `on_hand = 0` trong cùng transaction.
- Đã làm: 13 endpoint ([06 §4.5](../06-api-design.md#45-admin-apiv1admin-role-admin-hoặc-staff)), V26 (`hidden`, `category.version`). Ẩn thay cho xóa ở mọi cấp; PLP, PDP, menu, giỏ, checkout đều bỏ qua thứ bị ẩn.
  - **Hai admin cùng sửa**: client gửi lại `version` đã đọc. Đầu transaction chạy `UPDATE product SET version = version + 1 WHERE id = ? AND version = ?`; 0 dòng → 409. Chỉ dùng `@Version` của JPA thì không đủ: nó không biết bản admin đang nhìn trên màn hình, và sửa riêng phối màu hay SKU không làm tăng `version` của sản phẩm.
  - Dòng tồn kho do `inventory` tạo qua `OpenStockUseCase` (`MANDATORY`): thêm size hỏng thì không còn dòng tồn kho mồ côi.
  - Khác thiết kế cũ: docs/06 ghi `ETag`/`If-Match` → 412, nay là `version` trong body → 409 như mọi xung đột khác của hệ thống. Luật publish chặt hơn: phối màu đang hiện mà thiếu ảnh hay size thì không publish được.
- Để lại cho WEB-15: màn hình cần "nói rõ ai vừa sửa" khi 409, hiện id admin chỉ có ở log, chưa lưu ở DB.
- Test: `AdminCatalogIT`, `ProductTest.AdminEdits`, `CategoryTest`, `AccessControlIT` (13 endpoint). Ảnh trong IT chèn thẳng DB vì API ảnh ở ADM-02.

---

## 6. Sprint 19 — "Ảnh, kho, staff"

**Sprint goal**: admin gắn ảnh và điều chỉnh kho qua API; staff xử lý đơn trên web; staging được theo dõi.

### INF-11 — Metrics, kiểm tra còn sống (3 SP) ✅

- Chốt D-11. `/actuator/prometheus`, log dạng JSON có `requestId` ở profile staging, `server.shutdown=graceful`.
- Một dịch vụ uptime miễn phí gọi `/actuator/health/readiness` qua basic auth, báo khi sập; bắt đầu đếm NFR-AVAIL-01.
- Đã làm (phần không cần VPS): `/actuator/prometheus` có mốc thời gian theo route; log JSON bật bằng biến môi trường ở compose staging (không thêm profile, [11 §1](../11-observability.md#1-logging)); readiness ra internet sau basic auth; [runbook §7](../runbooks/staging.md#7-theo-dõi). `backup.sh` gọi `BACKUP_PING_URL` khi xong, để bên ngoài báo khi backup hỏng.
- Sửa ba chỗ chỉ lộ ra khi thử:
  - **Readiness không hỏi DB** (mặc định của Spring Boot): mất DB vẫn báo 200. Thêm `db` vào nhóm readiness.
  - **`graceful` có sẵn nhưng chưa đủ**: Docker giết sau 10 giây còn app được phép chờ 30, và việc `@Async` (email quên mật khẩu, xóa hàng đã mua khỏi giỏ) bị bỏ dở. Đặt `stop_grace_period: 40s`, chờ request 20 giây, việc nền 10 giây.
  - **nginx chờ 60 giây** khi backend vừa tắt: `proxy_connect_timeout 3s`.
- Đã thử ở máy dev (2026-12-16), bản sao compose staging với chứng chỉ tự ký: tắt DB → readiness 503; request kéo dài 12 giây vẫn trả 200 dù app nhận lệnh tắt giữa chừng; email quên mật khẩu vẫn gửi khi tắt app ngay sau đó (bỏ cấu hình chờ thì mất thư).
- UptimeRobot kiểm tra `readiness` 5 phút một lần, thử tắt backend và nhận được email báo Down. NFR-AVAIL-01 đếm từ 2026-12-17.
- `backup.sh` gọi được check ở healthchecks.io (2026-12-17).

### ADM-02 — Ảnh sản phẩm (5 SP) ✅

- Chốt Q-3. `ImageStoragePort` (driven) ở `catalog`; adapter S3-compatible (SeaweedFS ở dev, IT bằng Testcontainers chạy image SeaweedFS; R2 ở staging/prod). Thêm SeaweedFS vào `docker-compose.yml` và `docker-compose.stack.yml` (dời từ INF-08).
- Trình duyệt xin presigned URL, tải thẳng lên kho ảnh, rồi báo backend gắn ảnh vào phối màu. Kiểm loại file (JPEG, PNG, WebP), cỡ tối đa, thứ tự ảnh.
- Web thêm host ảnh vào `images.remotePatterns`. → Đổi lúc làm, xem dưới.
- Đã làm: `POST /admin/media/presigned-upload`, `PUT /admin/colorways/{id}/images` ([06 §4.5](../06-api-design.md#45-admin-apiv1admin-role-admin-hoặc-staff)); `S3ImageStorageAdapter` (AWS SDK v2); SeaweedFS 4.58 trong hai compose và trong IT.
  - **Gắn, bỏ, xếp lại ảnh là một lệnh**: gửi cả danh sách mới kèm `version`. Không cần ba endpoint, và hai admin không trộn thứ tự của nhau.
  - **Không tin lời khai của trình duyệt**: loại file và số byte nằm trong chữ ký nên kho từ chối file khác; lúc gắn, backend đọc 12 byte đầu để chắc là ảnh thật. Kiểm trong kho xong mới mở transaction, không giữ kết nối DB lúc chờ mạng.
  - **Không dùng `images.remotePatterns`**: Next ghi cứng host lúc build, trái D-2 (một image cho mọi môi trường). DB lưu `/media/products/<uuid>.webp`, route handler của web lấy file theo `IMAGE_ORIGIN_URL` lúc chạy. Đổi kho hay domain không phải sửa DB.
  - File gỡ khỏi phối màu vẫn ở trong kho vì đơn cũ còn trỏ tới (TD-28).
- Kiểm tay (2026-12-16) bằng `docker-compose.stack.yml`: tải PNG 132 KB từ "trình duyệt" lên SeaweedFS, gắn, publish; trang sản phẩm có ảnh, `next/image` trả WebP 3,4 KB. Chưa thử với R2 thật: cần tài khoản ở INF-10.

### ADM-03 — Tồn kho cho admin (5 SP) ✅

- FR-ADM-02, chốt D-10. `POST /admin/skus/{id}/stock-adjustments` (`delta`, `note`). Sổ `inventory_movement` đã có `actor` (ghi id admin) và `reason` (mã loại: thêm `RECEIVE`, `ADJUST`); thêm cột `note` cho lý do admin gõ.
- Acceptance: 50 lần đặt đơn và 50 lần giảm kho cùng lúc trên một SKU (vượt cỡ pool) → bất biến `on_hand − reserved ≥ 0` luôn đúng, sổ kho cộng lại khớp `on_hand`.
- *Cốt lõi*: câu `UPDATE` có điều kiện và test đua, chủ dự án tự viết. → Chủ dự án giao lại, tự review (2026-12-16).
- Đã làm: một câu `UPDATE … SET on_hand = on_hand + :delta WHERE on_hand + :delta >= reserved RETURNING …` cho cả tăng và giảm (`StockAdjustmentJdbcAdapter`), dòng sổ ghi trong cùng transaction; V27 (`note`, mã `RECEIVE`, ràng buộc: chỉnh tay phải có `actor` và `note`).
  - Thêm ngoài mô tả ban đầu: **bắt buộc `Idempotency-Key`**, dùng lại filter của đặt đơn. "+50" gửi hai lần là thừa 50 đôi không có thật, và API này không có `version` để chặn.
  - Bỏ `StockItem.adjust()`, `restock()`, `InsufficientStockException` (M1): đọc rồi ghi đè, đúng cách D-10 cấm, không code nào chạy thật dùng tới.
- Test đua: 60 đôi, 50 khách giữ và 50 lần giảm cùng lúc → đúng 60 bên được, hàng trống về 0, cộng sổ ra đúng `on_hand` và `reserved`; 50 lần tăng và 50 lần giảm → không mất lần nào.
- Để lại cho WEB-15: chưa có API **đọc** tồn kho từng SKU của một sản phẩm, màn hình admin cần.

### WEB-16 — Màn hình đơn cho staff (5 SP) ✅

- `/admin/orders`: lọc trạng thái, ngày; chi tiết đơn; nút chuyển trạng thái (mã vận đơn khi giao), hủy kèm lý do. API có từ ORD-10.
- TD-25: đo `EXPLAIN (ANALYZE, BUFFERS)` câu danh sách với vài chục nghìn đơn seed, thêm index nếu cần, ghi `docs/perf/`.
- Đã làm: hai trang `/admin/orders`, `/admin/orders/[orderNumber]` ([07](../07-frontend.md)); link "Quản lý đơn hàng" trong menu tài khoản của `STAFF`, `ADMIN`.
  - **Bổ sung API**: ORD-10 chưa có API đọc chi tiết đơn cho staff, thêm `GET /admin/orders/{n}` ([06](../06-api-design.md)). API trả `nextSteps` để web không chép lại bảng chuyển trạng thái.
  - **Hủy từ màn hình cũ**: nhân viên đang nhìn "Đang chuẩn bị hàng" bấm hủy đúng lúc đồng nghiệp vừa gửi hàng đi thì server từng chấp nhận, và kho cộng lại hàng đang trên đường. Nay hủy phải gửi `from` là trạng thái đang nhìn thấy, khác thì 409.
  - **Khác Q-4 một chỗ**: server Next chỉ chặn được người chưa đăng nhập, không chặn được theo vai trò vì access token chỉ ở trình duyệt. Vai trò do `StaffGate` (giao diện) và API (403) kiểm.
  - **TD-25**: không thêm index. Trang đầu ~20 ms với 50.000 đơn. Trang cuối mất 0,7–0,9 s, viết lại câu SQL còn 36–75 ms ([perf](../perf/staff-orders.md)).

---

## 7. Sprint 20 — "Admin trên web, đo, phát hành"

**Sprint goal**: admin làm mọi việc trên web, không cần Swagger; có số đo k6 trên staging; phát hành `v0.6.0`.

### WEB-15 — Admin catalog trên web (8 SP) ✅

- Chốt Q-4. Nhóm route `/admin`, server chặn không phải `ADMIN`. Danh sách sản phẩm (tìm, lọc trạng thái), form sản phẩm → phối màu → SKU → ảnh (kéo thả thứ tự), tồn kho từng SKU, publish.
- Lưu xong gọi `revalidateTag` (D-9). Form theo RHF + Zod như checkout; lỗi 409 thì tải lại và nói rõ ai vừa sửa.
- Đã làm: ba trang dưới `/admin/products` ([07](../07-frontend.md)), chỉ `ADMIN`; link "Quản lý sản phẩm" trong menu.
  - **Bổ sung API**: `GET /admin/products/{id}/last-edit` và `/stock` ([06](../06-api-design.md)); V28 lưu id admin sửa gần nhất.
  - **409 không tự tải lại**: tự tải thì mất chữ admin đang gõ. Trang báo ai vừa sửa, khóa các nút lưu và để admin bấm "Tải lại bản mới".
  - **D-9**: xóa cache qua một Route Handler của Next. Route hỏi backend bằng token của người gọi, nên chỉ `ADMIN` xóa được cache.
  - **Chưa có màn hình danh mục**: kế hoạch không ghi, API có từ ADM-01. Ghi TD-29.

### QA-04 — E2E cho admin và staff (3 SP) ✅

- E2E-06: admin tạo sản phẩm + phối màu + SKU + ảnh, nhập kho, publish → khách thấy ở danh sách, thêm vào giỏ được.
- Staff đưa một đơn COD tới `DELIVERED` trên web.
- Đã làm: `admin-catalog.spec.ts` (E2E-06), `staff-orders.spec.ts` (E2E-08, mã mới vì E2E-07 đã dành cho a11y). Bộ E2E có thêm kho ảnh SeaweedFS để admin tải ảnh thật.
  - E2E-06 cho khách mở danh sách **trước** khi publish, để trang vào cache. Thử chặn bước xóa cache (D-9) thì test đỏ đúng ở chỗ khách tải lại danh sách.

### PERF-04 — k6 trên staging (3 SP) ✅

- Chốt D-12. Kịch bản `load-tests/`: PLP và PDP ở 100 RPS (NFR-PERF-01), đặt đơn ở 20 RPS, nửa vãng lai nửa thành viên (NFR-PERF-02). So với số đo ở máy dev.
- Đã làm (2026-12-17, [perf/staging-k6.md](../perf/staging-k6.md)): danh sách p95 142 ms, chi tiết 95 ms ở 100 RPS; đặt đơn 127 ms ở 20 RPS, 0 lỗi.

### REL-06 — Phát hành `v0.6.0` (1 SP) ✅

- Như REL-05. Chạy tay trên **staging** với Stripe test mode, gõ thẻ vào ô nhập thẻ thật (R-7). Cập nhật docs/17 cho các use case mới.
- Chạy trên staging ngày 2026-12-17, bằng script điều khiển trình duyệt Edge thật, không phải gõ tay: admin tạo sản phẩm, tải ảnh lên R2, nhập 7 đôi, đưa ra bán; khách thấy ngay, ảnh tải được; thẻ `4000…0002` gõ vào ô Stripe bị từ chối và báo đúng; trả lại bằng `4242…` → webhook → "Đã thanh toán"; nhân viên giao tới "Đã giao hàng" (đơn `SS-2026-001504`). Cookie phiên có `Secure`, `navigator.locks` có trên trang (R-2).
- docs/17 thêm phần 25–27: hai admin cùng sửa, chỉnh kho, tải ảnh.

### Co giãn (5 SP, nếu kịp)

- TD-15 (2 SP): hạn tổng cho một lần gọi Stripe.
- TD-19 + TD-23 (3 SP): job hoàn tiền lùi thời gian giữa các lần thử, coi `charge_already_refunded` là đã hoàn.

**Demo cuối sprint**: gộp một PR nhỏ → xem pipeline đưa lên staging → admin tạo sản phẩm → khách mua trên staging → staff giao đơn → rollback về bản trước.

---

## 8. Rủi ro và điều chỉnh phạm vi

| Rủi ro | Xử lý |
|---|---|
| Hạ tầng lần đầu làm, ước lượng sai | INF-08, INF-09 đặt ở sprint đầu, cùng việc backend nhỏ (ORD-12, CART-06) để dời được nếu tràn; không dời staging |
| Lộ secret khi deploy (log của Actions, image, repo) | D-6; `docker history` và log job được kiểm trong acceptance của INF-08, INF-10 |
| Staging trên internet khi chưa có khóa đăng nhập sai, rate limit (M7) | Basic auth cho các trang web, API dựa vào JWT và phân quyền (D-7); staging không gửi mail ra ngoài, chỉ vào Mailpit (Q-5) |
| Admin điều chỉnh kho làm sai số giữ hàng | D-10: không ghi đè dòng, câu `UPDATE` có điều kiện, test đua vượt cỡ pool |
| Chi phí staging tăng dần | Q-2; ghi chi phí thật mỗi tháng vào retro |
| Sprint 19 tràn | Đường cắt theo thứ tự: kéo thả thứ tự ảnh → tìm kiếm trong danh sách admin → WEB-16 chỉ còn danh sách + chuyển trạng thái. Không cắt test đua của ADM-03 |
| AI viết hộ phần cốt lõi ([13 §6](../13-roadmap-backlog.md#6-dùng-ai-coding-tools-có-kiểm-soát)) | Hai phần đánh dấu "cốt lõi" (INF-10 job deploy + rollback, ADM-03 câu kho + test đua): chủ dự án tự viết, Claude giải thích và review |

Không làm ở M5: trả hàng (M6, Q-1), production thật, nhiều instance sau load balancer (NFR-SCAL-01, M8), Kubernetes, Terraform (M9), dashboard Grafana và cảnh báo theo SLO (M8), import CSV (M6), audit log (M7).

## 9. Retro M5

> **Bản nháp**: Claude viết từ số liệu. Phần cảm nhận cần chủ dự án tự viết lại.

### 9.1. Số liệu

| | Kế hoạch | Thực tế |
|---|---|---|
| Story | 66 SP lõi + 5 SP co giãn, 4 sprint | 66 SP lõi; chưa làm phần co giãn |
| Test backend | giữ ngưỡng | 1.046 unit + 436 IT (M4: 975 + 358), JaCoCo ≥ 80%, PIT domain ≥ 80% |
| Test frontend, E2E | E2E-01..06 | 357 test Vitest (M4: 242), 14 test Playwright (M4: 12) |
| Deploy staging | tự động | 48 giây cho frontend, tính riêng job deploy |
| Rollback | ≤ 5 phút | 85 giây, gồm backup và smoke |
| p95 trên staging | 300 ms, 800 ms | danh sách 142 ms, chi tiết 95 ms, đặt đơn 127 ms |

### 9.2. Làm tốt

- Thử phần hạ tầng ở máy dev trước khi có máy chủ (chứng chỉ, backup, image hỏng), nên dựng staging thật ít bất ngờ.
- Các chốt chặn làm đúng việc ở lần đầu: Trivy chặn backend có lỗ hổng, job deploy tự bỏ qua, staging giữ bản cũ.
- Kiểm cả dữ liệu sau khi đo tải, không chỉ thời gian: số hàng giữ khớp ở mọi SKU.

### 9.3. Cần cải thiện

- **Phút GitHub Actions gần cạn** chỉ sau một tuần (khoảng 1.830 trên 2.000), phát hiện rất muộn. Đã giảm phần chạy lặp ([10 §5.2](../10-devops.md#52-tiết-kiệm-phút-actions)).
- `apk upgrade` trong Dockerfile không có tác dụng ở CI vì lấy từ cache, tưởng đã vá mà chưa.
- Kho ảnh R2 cấu hình sau cùng, dù ADM-02 xong từ Sprint 19.
- Job deploy dự định chủ dự án tự viết, cuối cùng Claude viết. *(Chủ dự án bổ sung: tự giải thích lại được từng bước của `deploy.sh` và `deploy-staging.yml` chưa.)*
- *(Chủ dự án bổ sung: chi phí staging thật của tháng, theo §8.)*

### 9.4. Mang sang M6

- TD-15 (hạn tổng khi gọi Stripe), TD-19, TD-23 (hoàn tiền), FR-ORD-10 trả hàng cả đơn, TD-09 (trang 404 trả mã 200).
- Quyết định repo public hay private: public thì Actions miễn phí, nhưng phải quét secret cả lịch sử Git trước.
- Deploy còn gián đoạn API vì chỉ có một instance (NFR-OPS-01 phần "không downtime").
