# Lộ trình sau M6 — AI-1, M6b, M7, AI-2, M8, AI-3, M9

| | |
|---|---|
| **Trạng thái** | 📋 Định hướng (2026-12-17). Chỉ [M6](m6-plan.md) đã chốt chi tiết |
| **Dùng để làm gì** | Biết mỗi mốc làm gì, vì sao theo thứ tự này, khi nào coi là xong |
| **Không phải** | Kế hoạch sprint. SP ở đây là ước lượng thô; gần xong mốc trước thì viết `m<N>-plan.md` cho mốc sau, chốt lại phạm vi, SP và quyết định kỹ thuật |
| **Nhịp** | 16 SP/sprint, sprint 2 tuần |

## 1. Thứ tự các mốc

| # | Mốc | Một câu | SP | Sprint | Phiên bản |
|---|---|---|---|---|---|
| 1 | [**M6** Sự kiện và tìm kiếm](m6-plan.md) | Email không mất, tìm được hàng bằng từ khóa | 62 | 4 (21–24) | `v0.7.0` |
| 2 | [**AI-1** Tìm kiếm ngữ nghĩa và RAG](#3-ai-1--tìm-kiếm-ngữ-nghĩa-và-rag) | Tìm theo nhu cầu, hỏi đáp chính sách có nguồn, có bộ eval | 48 | 3 (25–27) | `v0.8.0` |
| 3 | [**M6b** Khuyến mãi, đánh giá, trả hàng](#4-m6b--khuyến-mãi-đánh-giá-trả-hàng) | Đủ vòng đời mua hàng | 45 | 3 (28–30) | `v0.9.0` |
| 4 | [**M7** Bảo mật](#5-m7--bảo-mật) | Đủ an toàn để mở cho người lạ | 39 | 3 (31–33) | `v0.10.0` |
| 5 | [**AI-2** Agent cho khách](#6-ai-2--agent-cho-khách) | Agent mua sắm và chăm sóc khách, có phân quyền, có duyệt | 64 | 4 (34–37) | `v0.11.0` |
| 6 | [**M8** Quy mô và độ tin cậy](#7-m8--quy-mô-và-độ-tin-cậy) | Chịu được giờ mở bán, nhìn thấy hệ thống | 49 | 4 (38–41) | `v0.12.0` |
| 7 | [**AI-3** Agent vận hành](#8-ai-3--agent-vận-hành) | Agent phân tích cho admin, thí nghiệm multi-agent | 39 | 3 (42–44) | `v0.13.0` |
| 8 | [**M9** Nâng cao (tùy chọn)](#9-m9--nâng-cao-tùy-chọn) | Kubernetes, Terraform, tách service | — | 2+ | — |

Từ M6 tới hết AI-3: **346 SP, 24 sprint, khoảng 11 tháng**. Dừng sau AI-2 (17 sprint, khoảng 8 tháng) đã có một câu chuyện portfolio trọn vẹn.

```
M6 ──► AI-1 ──────────────┐
 │                        ├──► AI-2 ──┐
 └───► M6b ──► M7 ────────┘           ├──► AI-3
               └────────► M8 ─────────┘ ──► M9
```

| Phụ thuộc | Vì sao |
|---|---|
| AI-1 cần M6 | Hybrid search cần full-text làm một nửa và làm mốc so sánh; cập nhật embedding đi qua outbox |
| AI-2 cần AI-1 | Agent dùng lại tìm kiếm, RAG, agent-service và bộ eval |
| AI-2 cần M6b | Agent chăm sóc khách soạn yêu cầu trả hàng, áp mã giảm giá |
| AI-2 cần M7 | Chat công khai mà không có rate limit thì người lạ tiêu hết ngân sách; ghi dữ liệu cần audit log |
| AI-3 cần M8, M6b | Số liệu doanh thu ở M8; đánh giá để tóm tắt ở M6b |

## 2. Kết quả review trước khi viết lộ trình

| # | Phát hiện | Xử lý |
|---|---|---|
| 1 | Mô tả của mọi sản phẩm seed là `"Seed product N."` (`DevDataSeedService`). Tìm theo ý nghĩa không có gì để tìm | RAG-01 làm **đầu tiên** ở AI-1 |
| 2 | `/api/v1/**` trên staging **không** qua basic auth. AI-1 làm trước M7 nên API gọi mô hình AI mở cho cả internet khi chưa có rate limit | Trần chi phí toàn hệ thống mỗi ngày và công tắc tắt AI có ngay ở AI-1 (RAG-06) |
| 3 | Image `postgres:16-alpine` không có pgvector. Đổi sang image Debian thì thư viện so sánh chữ khác, index trên cột chữ có thể sai thứ tự | RAG-03: chuyển bằng dump rồi restore, không gắn volume cũ vào image mới |
| 4 | Máy staging 4 GB; các container hiện có đã được cấp trần khoảng 2,6 GB, còn thêm RabbitMQ, agent-service, Redis, Prometheus. Tín dụng Azure hết hạn 2027-02-04 | Đo lại RAM trước AI-1, quyết định máy mới cùng lúc. Grafana dùng bản cloud miễn phí |
| 5 | M7 ghi 1–2 sprint, M8 ghi 3 sprint. Liệt kê việc ra thì khoảng 39 và 49 SP | M7 3 sprint, M8 4 sprint |
| 6 | Không có yêu cầu nào cho xác thực email, duyệt đánh giá, phần AI; NFR-A11Y-01 chưa thuộc mốc nào | Thêm FR-ACC-07, FR-REV-04, FR-AI-*, NFR-AI-* vào [02](../02-srs.md); a11y vào M7 |
| 7 | Tầm nhìn bắt buộc backend Java, và loại hệ thống gợi ý bằng ML | Nghiệp vụ vẫn ở Java; chỉ agent-service dùng Python. Gợi ý cá nhân hóa theo hành vi vẫn ngoài phạm vi ([00 §5](../00-vision-scope.md#5-phạm-vi)) |
| 8 | Nhiều tài liệu còn ghi M6 dùng OpenSearch, mã giảm giá | Đã sửa theo [m6-plan](m6-plan.md); ADR cũ giữ nguyên vì là lịch sử |

---

## 3. AI-1 — Tìm kiếm ngữ nghĩa và RAG

**Mục tiêu**: gõ "giày đi mưa không trơn" ra đúng loại giày, dù tên sản phẩm không có những chữ đó; hỏi "trả hàng mất bao lâu" được trả lời kèm nguồn. Mọi lựa chọn có số đo.

| Story | Làm gì | SP |
|---|---|---|
| RAG-01 | **Dữ liệu sản phẩm có nghĩa**: mô tả tiếng Việt và thuộc tính (chống nước, mặt sân, độ êm, form) nhất quán với nhau. Có cách cập nhật DB đã seed, vì seed chỉ chạy khi DB trống | 5 |
| RAG-02 | **Bộ eval retrieval**: khoảng 150 câu tìm viết tay có nhãn, chia tập chỉnh và tập kiểm tra giữ kín; đo nDCG@10, recall@50, MRR. Chấm tìm kiếm M6 làm mốc so sánh | 5 |
| RAG-03 | **Embedding**: pgvector, so 2–3 mô hình embedding trên RAG-02 rồi chọn. Sản phẩm đổi thì sự kiện outbox tính lại; nội dung không đổi thì bỏ qua; đổi mô hình thì chạy song song hai phiên bản rồi chuyển | 8 |
| RAG-04 | **Hybrid search**: full-text + vector, gộp bằng RRF, vẫn áp bộ lọc giá, size còn hàng. Nằm trong module `search` của Java | 8 |
| RAG-05 | **Hiểu câu tìm và rerank**: "giày chạy dưới 2 triệu size 42" tách thành bộ lọc mà khách thấy và bỏ được. Ablation từng phần; phần nào không đáng độ trễ và chi phí thì bỏ | 5 |
| RAG-06 | **Khung agent-service** (Python): CI, image, deploy, trace. Một cổng gọi mô hình chung: timeout, thử lại, ghi token, trần chi phí mỗi ngày, công tắc tắt | 5 |
| RAG-07 | **RAG chính sách**: giao hàng, đổi trả, thanh toán. Trả lời có trích dẫn; tài liệu không có thì nói không biết | 5 |
| RAG-08 | **Eval trong CI**: PR chạm tới phần AI chạy bộ nhỏ, bộ đầy đủ chạy theo lịch | 3 |
| WEB-19 | Nhãn bộ lọc tự tách ở trang tìm kiếm; khung hỏi đáp ở trang chính sách | 3 |
| REL-08 | Phát hành, báo cáo `docs/perf/retrieval-eval.md` | 1 |

**Xong khi**
- [ ] Có bảng ablation: full-text → + vector → + RRF → + rerank, mỗi dòng có nDCG@10, p95, chi phí mỗi 1.000 lượt tìm.
- [ ] Hybrid hơn full-text ở câu tìm theo nhu cầu, và không kém ở câu tìm theo tên hoặc mã.
- [ ] Mô hình AI chết hoặc hết ngân sách: tìm kiếm tự về full-text, shop không lỗi.
- [ ] RAG: câu ngoài tài liệu thì từ chối; mỗi ý trả lời có nguồn đúng.

**Cần chốt đầu mốc**: mô hình embedding và LLM (chất lượng tiếng Việt, giá, dữ liệu gửi đi có bị dùng để huấn luyện không); ngân sách mỗi tháng; RAG-07 dùng vector hay đưa thẳng cả tài liệu vào prompt (tài liệu ngắn thì cách sau có thể tốt hơn, phải đo).

**Bẫy cần tránh**: mô tả do LLM viết mà câu eval cũng do LLM viết thì điểm cao giả tạo. Câu eval phải viết tay.

## 4. M6b — Khuyến mãi, đánh giá, trả hàng

**Mục tiêu**: shop có đủ vòng đời mua hàng: giảm giá, mua, đánh giá, trả.

| Story | Làm gì | Yêu cầu | SP |
|---|---|---|---|
| PROMO-01 | Mã giảm giá: % hoặc số tiền, thời hạn, số lượt, đơn tối thiểu, phạm vi. API cho admin | FR-PROMO-01 | 5 |
| PROMO-02 | Áp mã ở checkout: lý do từ chối rõ, sản phẩm loại trừ, không vượt số lượt khi nhiều người cùng dùng. Đơn hủy hoặc hết hạn thì trả lại lượt (TD-05) | FR-PROMO-02, 03, FR-CART-07, FR-CAT-10 | 8 |
| WEB-20 | Ô nhập mã ở checkout; màn hình quản lý mã | FR-CART-07 | 5 |
| RVW-01 | Viết đánh giá sau khi nhận hàng, mỗi sản phẩm một lần; nhân viên duyệt rồi mới hiện | FR-REV-02, 03, 04 | 5 |
| WEB-21 | Form đánh giá, danh sách ở trang sản phẩm, màn hình duyệt | FR-REV-03, 04 | 3 |
| RET-01 | Trả cả đơn trong 30 ngày: khách gửi yêu cầu, nhân viên nhận hàng hoặc từ chối (thêm `RETURN_REQUESTED → DELIVERED` vào `OrderStatus`), hoàn tiền, nhập lại kho, trừ số bán (REV-06) | FR-ORD-10, BD-16, BD-17 | 8 |
| WEB-22 | Màn hình trả hàng cho khách và nhân viên | FR-ORD-10 | 3 |
| IMP-01 | Nhập sản phẩm từ CSV, báo rõ dòng lỗi, chạy lại không tạo trùng | FR-ADM-03 | 5 |
| QA-06, REL-09 | E2E mã giảm giá và trả hàng; phát hành | | 3 |

**Xong khi**
- [ ] 100 người cùng dùng mã còn 10 lượt: đúng 10 đơn được giảm.
- [ ] Trả đơn có mã giảm giá: hoàn đúng số tiền khách **đã trả**, không phải giá gốc.
- [ ] Người chưa nhận hàng không viết được đánh giá.

**Cần chốt đầu mốc**: trả hàng rồi có được dùng lại lượt của mã không; sửa đánh giá có phải duyệt lại không.

## 5. M7 — Bảo mật

**Mục tiêu**: mở staging cho người lạ mà không sợ, và đủ điều kiện mở chat AI.

| Story | Làm gì | Yêu cầu | SP |
|---|---|---|---|
| SEC-01 | Redis và rate limit theo IP, theo tài khoản, theo địa chỉ email nhận thư. IP khách lấy đúng sau Cloudflare và nginx | NFR-SEC-04 | 5 |
| SEC-02 | Khóa 15 phút khi sai mật khẩu 5 lần | FR-ACC-03 | 3 |
| AUTH-04 | Xác thực email khi đăng ký | FR-ACC-07 | 5 |
| AUTH-05 | Đăng nhập Google; chỉ nối vào tài khoản cũ khi email đã xác thực ở cả hai bên | FR-ACC-06 | 5 |
| SEC-03 | Audit log mọi thao tác của admin và nhân viên: ai, lúc nào, đổi gì | FR-ADM-04 | 5 |
| SEC-04 | CodeQL, quét thư viện, quét secret trong CI, SBOM | NFR-SEC-02 | 3 |
| SEC-05 | Rà OWASP Top 10, threat model cho đăng nhập, thanh toán, quản trị, và trước cho agent | — | 5 |
| WEB-23 | Khả năng tiếp cận: axe-core trong Playwright cho luồng mua, sửa lỗi tìm được | NFR-A11Y-01 | 5 |
| QA-07, REL-10 | E2E đăng nhập, khóa; phát hành | | 3 |

**Xong khi**
- [ ] Báo cáo threat model; CI quét sạch lỗ hổng High/Critical.
- [ ] Bắn 1.000 lượt đăng nhập sai: bị chặn, người dùng khác không bị ảnh hưởng.
- [ ] Luồng mua hàng dùng được hoàn toàn bằng bàn phím.

**Cần chốt đầu mốc**: kẻ xấu có thể cố tình gõ sai để khóa tài khoản người khác, xử lý sao; Redis chết thì cho qua hay chặn. (Basic auth của trang web đã bỏ ngày 2026-12-19, sau rate limit của REV-08; `/mail` vẫn khóa.)

## 6. AI-2 — Agent cho khách

**Mục tiêu**: agent làm việc thật trên dữ liệu thật, nhưng **không thể** làm quá quyền của khách, kể cả khi bị prompt injection.

```
Trình duyệt ──SSE──► agent-service (Python) ──MCP, token hẹp──► Spring Boot ──► PostgreSQL
     │                                                              ▲
     └── khách bấm "Xác nhận", gửi bằng token của chính khách ──────┘
```

| Story | Làm gì | SP |
|---|---|---|
| AGT-01 | **Danh tính agent**: Java đổi phiên của khách lấy token vài phút, chỉ có quyền gọi công cụ agent, gắn đúng một khách. Token này không bấm xác nhận được | 5 |
| AGT-02 | **MCP server** trong Spring Boot, công cụ đọc: tìm hàng, tồn kho, giỏ, đơn của tôi, chính sách. Công cụ gọi qua tầng `application` như controller, không có đường tắt | 5 |
| AGT-03 | **Đề xuất và xác nhận**: agent chỉ tạo đề xuất (thêm giỏ, áp mã, hủy đơn, yêu cầu trả). Khách bấm thì Java chạy **đúng nội dung đã hiện**, một lần, có hạn; giá hoặc tồn kho đã đổi thì báo lại | 8 |
| AGT-04 | **Runtime**: vòng lặp agent, lưu trạng thái để chạy tiếp sau khi service chết, dừng chờ xác nhận, giới hạn số bước, token, thời gian; nén context; streaming | 8 |
| AGT-05 | **Agent mua sắm**: hỏi lại khi thiếu thông tin, tìm, so sánh, đề xuất thêm giỏ | 5 |
| AGT-06 | **Agent chăm sóc khách**: tra đơn, giải thích chính sách, kiểm điều kiện trả, soạn yêu cầu, chuyển cho người thật kèm tóm tắt | 8 |
| WEB-24 | Khung chat: streaming, thẻ sản phẩm, thẻ xác nhận, dừng giữa chừng, dùng được bằng bàn phím | 8 |
| AGT-07 | **Eval agent**: kịch bản kèm khách giả lập; chấm **trạng thái cuối trong DB** trước, rồi tới đường đi; mỗi kịch bản chạy nhiều lần để đo độ ổn định; LLM-judge phải khớp nhãn người chấm mới được dùng | 8 |
| AGT-08 | **Red team**: injection trực tiếp, gián tiếp (lệnh giấu trong đánh giá, tên sản phẩm), đọc đơn người khác, dụ lộ prompt, đốt token | 5 |
| AGT-09 | Trace từng bước (OpenTelemetry), chi phí mỗi phiên; không gửi số điện thoại, địa chỉ cho mô hình; hội thoại tự xóa sau 30 ngày | 3 |
| REL-11 | Phát hành, video demo | 1 |

**Xong khi**
- [ ] Bộ red team: **0** lần ghi dữ liệu không qua xác nhận, **0** lần lộ dữ liệu khách khác. Chặn bằng quyền ở Java, không phải bằng lời dặn trong prompt.
- [ ] Tỉ lệ hoàn thành việc đạt ngưỡng chốt sau lần đo đầu (đề xuất ≥ 85%, và ≥ 70% khi đòi đúng cả 3 lần chạy liên tiếp).
- [ ] Tắt agent-service giữa hội thoại, bật lại: chạy tiếp, không làm lại việc đã xong.
- [ ] Giá, tồn kho trong câu trả lời luôn khớp dữ liệu công cụ trả về.

**Cần chốt đầu mốc**: framework agent hay tự viết vòng lặp; khách vãng lai được dùng tới đâu (đề xuất: chỉ tìm hàng và hỏi chính sách); thư viện MCP cho Spring Boot 4 đã ổn định chưa (thử trước 1 ngày).

**Không làm**: agent tự thanh toán, hoàn tiền, sửa giá.

## 7. M8 — Quy mô và độ tin cậy

**Mục tiêu**: mở bán giới hạn với tải lớn mà không bán quá, và nhìn thấy hệ thống đang ra sao. Thiết kế: [12](../12-scaling-flash-sale.md), [11](../11-observability.md).

| Story | Làm gì | Yêu cầu | SP |
|---|---|---|---|
| MON-01 | Prometheus, dashboard Grafana (API, kinh doanh, tài nguyên), SLO và cảnh báo | [11 §5](../11-observability.md#5-slo) | 5 |
| MON-02 | Trace xuyên suốt web, backend, RabbitMQ, agent-service | NFR-OBS-01 | 3 |
| INF-13 | Hai instance backend, deploy không gián đoạn | NFR-SCAL-01, NFR-OPS-01 | 5 |
| DROP-01 | Lịch mở bán, giới hạn mỗi khách; trước giờ thì API từ chối | FR-DROP-01, 02, 04 | 5 |
| DROP-02 | Hàng đợi ảo trên Redis, cấp lượt theo thứ tự, đối soát Redis với DB | FR-DROP-03 | 8 |
| WEB-25 | Đếm ngược, phòng chờ, màn hình lên lịch | FR-DROP-01..03 | 5 |
| PERF-05 | Thử tải Drop và viết báo cáo | NFR-SCAL-02, NFR-CONS-01 | 5 |
| LOY-01 | Tích điểm khi giao xong; trả hàng thì trừ lại điểm | FR-LOY-01, 02 | 5 |
| RPT-01 | Dashboard doanh thu, top sản phẩm, đơn theo trạng thái | FR-ADM-05 | 5 |
| OPS-01, REL-12 | Tự gây sự cố rồi viết postmortem; phát hành | | 3 |

**Xong khi**
- [ ] 500 người tranh 10 đôi: đúng 10 đôi được bán, không ai vượt giới hạn.
- [ ] Trang bình thường vẫn chạy trong lúc Drop.
- [ ] Deploy giữa lúc có tải: không request nào lỗi.

**Cần chốt đầu mốc**: 2.000 RPS khó đạt trên máy 2 vCPU. Thuê máy lớn vài giờ để đo, hay đo ở mức máy chịu được rồi ghi rõ.

## 8. AI-3 — Agent vận hành

**Mục tiêu**: admin hỏi "vì sao doanh thu tuần này giảm?" và nhận báo cáo có số liệu kiểm lại được.

| Story | Làm gì | SP |
|---|---|---|
| AGT-10 | **Lớp số liệu chỉ đọc**: chỉ số định nghĩa sẵn (doanh thu, tỉ lệ hủy, tồn kho), tài khoản DB chỉ đọc, giới hạn thời gian truy vấn. Agent chọn chỉ số, không viết SQL tùy ý | 5 |
| AGT-11 | **Agent phân tích**: lập kế hoạch, truy vấn nhiều bước, báo cáo mà mỗi con số dẫn về đúng truy vấn; nói rõ đâu là tương quan, chưa phải nguyên nhân | 8 |
| GEN-01 | **Tóm tắt đánh giá**: chạy nền qua RabbitMQ, chỉ khi đủ số đánh giá, mỗi ý dẫn về đánh giá gốc; gợi ý cho nhân viên lúc duyệt | 5 |
| GEN-02 | **Viết nháp mô tả sản phẩm** từ thuộc tính; admin sửa và duyệt rồi mới lưu | 3 |
| AGT-12 | **Thí nghiệm single-agent và multi-agent** trên cùng bộ eval: chất lượng, chi phí, độ trễ. Không hơn rõ thì giữ một agent | 5 |
| AGT-13 | **Vòng cải tiến**: nút hữu ích hay không, lấy mẫu hội thoại lỗi đã ẩn thông tin cá nhân đưa vào bộ eval, thử phiên bản prompt mới trên một phần người dùng | 5 |
| WEB-26 | Màn hình phân tích, tóm tắt đánh giá ở trang sản phẩm, nút viết nháp | 5 |
| REL-13 | Báo cáo tổng kết phần AI cho portfolio; phát hành | 3 |

**Xong khi**
- [ ] Trên dữ liệu có cài sẵn nguyên nhân (hết size, tăng giá…), agent tìm đúng nguyên nhân ở tỉ lệ chốt sau lần đo đầu.
- [ ] 100% con số trong báo cáo khớp truy vấn được dẫn.
- [ ] Có báo cáo single-agent so với multi-agent, kể cả khi kết quả là "không đáng".

**Fine-tuning** chỉ làm khi eval chỉ ra chỗ hổng mà prompt và retrieval không xử lý được.

## 9. M9 — Nâng cao (tùy chọn)

- Kubernetes ở máy dev (kind hoặc k3d): backend, frontend, agent-service, tự tăng số instance theo tải.
- Terraform dựng lại toàn bộ hạ tầng cloud từ đầu.
- Tách `notification` thành service riêng. `search` chỉ tách khi có số đo chứng minh cần.

Xong khi xóa sạch môi trường rồi dựng lại được bằng lệnh, không bấm tay.

## 10. Nguyên tắc chung cho phần AI

| Nguyên tắc | Nghĩa là |
|---|---|
| Nghiệp vụ và quyền ở Java | agent-service không nối thẳng vào bảng nghiệp vụ, chỉ gọi công cụ |
| Coi đầu ra của mô hình là dữ liệu không tin được | Kiểm kiểu, kiểm giới hạn, escape khi hiển thị |
| Ghi dữ liệu phải có người bấm | Xác nhận đúng nội dung, không phải "đồng ý" chung chung trong chat |
| AI hỏng thì shop vẫn bán | Có timeout, công tắc tắt, đường lui cho từng tính năng |
| Không có số đo thì chưa xong | Đổi prompt, mô hình, retrieval đều qua eval; ngưỡng chốt trước khi đo |
| Không để lộ thông tin khách | Không gửi họ tên, số điện thoại, địa chỉ cho mô hình; không ghi vào trace |
| Phiên bản hóa | Prompt, mô hình, embedding, bộ eval đều có phiên bản và ghi trong trace |

Dữ liệu shop là giả, nên điểm eval chứng minh **phương pháp làm**, không chứng minh hiệu quả kinh doanh.

ADR dự kiến, viết ở đầu story: agent-service bằng Python (RAG-06), embedding và pgvector (RAG-03), phân quyền và xác nhận của agent (AGT-01, AGT-03).

## 11. Chưa xếp mốc

Các ý có trong [00](../00-vision-scope.md), [08](../08-security.md) nhưng chưa thành yêu cầu. Đề xuất, chủ dự án chưa chốt:

| Ý | Đề xuất |
|---|---|
| Báo khi sản phẩm trong wishlist giảm giá; nhắc giỏ bị bỏ quên; bộ sưu tập, "Complete the look" | Để dành, chọn khi còn thời gian cuối mốc |
| Xóa tài khoản (ẩn danh hóa), banner đồng ý cookie | Để dành; bắt buộc trước khi có người dùng thật |
| Cổng thanh toán nội địa (TD-12), hãng vận chuyển (TD-13) | Để dành |
| Nhiều cách giao hàng, hoàn tiền một phần, đánh giá có ảnh, hạng thành viên | Bỏ: tốn công, học thêm ít |

## 12. Nếu thiếu thời gian

Cắt theo thứ tự: M9 → AGT-12, GEN-02 → LOY-01 → IMP-01 → AUTH-05 → RAG-05.
**Không cắt**: RAG-02, AGT-03, AGT-07, AGT-08 (eval, xác nhận, red team). Thiếu chúng thì phần AI chỉ là demo.
