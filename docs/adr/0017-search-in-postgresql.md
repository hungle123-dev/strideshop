# ADR-0017: Tìm kiếm và facet: PostgreSQL hay OpenSearch

- Trạng thái: Accepted (chủ dự án chọn đề xuất, 2026-12-20; làm ở SRCH-02)
- Ngày: 2026-12-20
- Liên quan: FR-SRCH-05, FR-SRCH-06, FR-SRCH-07, M6 plan Q-3, D-9, D-10, [ADR-0008](0008-search-read-model.md), TD-01, [perf/search.md](../perf/search.md)

## Bối cảnh

- M6 cần tìm theo tên, dòng, màu, chịu gõ sai nhẹ và gõ không dấu (D-10); bộ lọc hiện số kết quả, mỗi bộ lọc đếm bỏ qua chính nó (D-9); gợi ý khi gõ.
- Q-3 chọn "PostgreSQL trước", với ngưỡng chốt trước khi đo: p95 ở mức DB dưới 100 ms cho danh sách có đủ facet, dưới 50 ms cho gợi ý. Không đạt thì chủ dự án chọn giữa OpenSearch và giảm phạm vi.
- Số đo ở 15.000 sản phẩm, gấp 10 lần cửa hàng hiện tại ([perf/search.md](../perf/search.md)):
  - Tìm và gợi ý đạt, dư nhiều: 10–45 ms, gợi ý 2 ms.
  - Danh sách có facet đạt với danh mục con và từ khóa hẹp (75 ms).
  - Danh sách có facet **không đạt** khi tập kết quả lớn: danh mục gốc 140 ms, từ khóa một chữ rất rộng 224 ms.
  - Ở quy mô hiện tại (1.500 sản phẩm), mọi trường hợp dưới 35 ms.
- Đếm size **còn hàng** bằng cách join SKU với tồn kho mỗi lần tốn 170–330 ms. Nó chỉ nhanh khi `search` lưu sẵn, nghĩa là chấp nhận trễ.
- Máy staging 4 GB RAM; kế hoạch đã ghi "không chạy OpenSearch trên máy này".

## Các lựa chọn đã cân nhắc

1. **PostgreSQL, bảng tìm kiếm riêng của `search`, làm mới mỗi phút** (cách C ở perf/search.md).
   - Gồm: bảng hẹp đủ cột để lọc, `tsvector` trên chữ đã bỏ dấu, bảng từ để sửa lỗi gõ, mảng khóa facet. Job (ShedLock) dựng lại mỗi phút, khoảng 1–2 giây ở 15.000 sản phẩm.
   - (+) Không thêm dịch vụ, chạy được trên staging hiện tại. Đạt ngưỡng ở quy mô thật, dư hơn 3 lần.
   - (−) Ở 15.000 sản phẩm, danh mục gốc và từ khóa một chữ vượt ngưỡng (140–224 ms).
   - (−) Danh sách trễ tối đa 1 phút so với catalog và tồn kho: sản phẩm vừa ẩn còn thấy một lúc, size vừa hết còn trong bộ lọc. Trang sản phẩm và giỏ vẫn đọc dữ liệu thật.
2. **Như (1), giảm phạm vi**: tập kết quả trên một ngưỡng (ví dụ 10.000 phối màu) thì bộ lọc vẫn dùng được nhưng không hiện số; hoặc trang danh mục gốc dùng số đếm cache 60 giây.
   - (+) Đạt ngưỡng ở mọi trường hợp đo.
   - (−) Trang lớn nhất mất số đếm hoặc số đếm cũ hơn.
3. **OpenSearch**, nạp bằng event qua outbox.
   - (+) Facet trên tập lớn nhanh; có sẵn fuzzy, gợi ý.
   - (−) Thêm một dịch vụ cần ≥ 1–2 GB RAM: không vừa máy staging 4 GB, phải nâng máy.
   - (−) Phải nạp lại toàn bộ khi đổi mapping, và lệch dữ liệu là chuyện thường. Thêm khoảng 8–13 SP, mốc M6 dời theo.

## Quyết định

Chọn **(1)**, kèm cache 60 giây cho số đếm của trang không có từ khóa. Đây là phần rẻ nhất của (2) và không đổi những gì người dùng thấy. Khi làm, phạm vi chỉ mục được thu hẹp thêm:

- **Danh sách vẫn đọc dữ liệu thật**: trang kết quả, tổng số, giá, hết hàng đều như CAT-05/CAT-06, nên không trễ.
  - Chỉ mục `search.listing` (V34) chỉ trả lời hai việc: phối màu nào khớp chữ khách gõ (`c.id IN (SELECT … WHERE terms @@ …)`), và số đếm facet.
  - Như vậy hệ quả "sản phẩm vừa ẩn còn thấy một lúc" ở (1) chỉ còn ở phần tìm theo chữ: sản phẩm vừa ẩn không hiện nữa, vì danh sách vẫn lọc ẩn trên bảng thật.
- **Facet tách thành request riêng** `GET /api/v1/products/facets`, cùng tham số lọc. `/products` giữ nguyên dạng trả về; trang gọi hai request song song, và số đếm chậm không làm chậm danh sách.
- **Sửa lỗi gõ** bằng bảng `search.word` có index trigram: mỗi từ khách gõ không có trong từ điển được thay bằng tối đa 3 từ gần nhất (`similarity`). Từ không giống từ nào thì kết quả rỗng, không đoán bừa.
  - Từ điển chỉ chứa từ của phối màu đang bán, nên sửa lỗi gõ không dẫn tới sản phẩm nháp hay đã ẩn.
- **Sắp xếp** vẫn mặc định `newest` khi có từ khóa; chưa có sắp theo độ liên quan (ngoài phạm vi M6).

## Hệ quả

- (+) Không thêm dịch vụ; staging giữ nguyên. Ở quy mô thật (1.500 sản phẩm) mọi truy vấn dưới 35 ms.
- (+) Job `SearchIndexJob` (ShedLock, mỗi `strideshop.search.refresh-interval` = 1 phút, chạy 5 giây sau khi khởi động) chỉ ghi dòng có thay đổi (`IS DISTINCT FROM`): mỗi phút thường vài dòng, bảng không phình.
- (−) Số đếm facet và kết quả tìm chữ trễ tối đa 1 phút so với catalog và tồn kho. Số đếm trang không có chữ còn có thể cũ thêm 60 giây vì cache (`strideshop.search.facet-cache-ttl`).
  - Hệ quả thấy được: số trên bộ lọc có thể lệch một chút với tổng số của danh sách ngay sau khi tồn kho đổi.
- (−) Cache nằm trong bộ nhớ từng instance (Caffeine). Nhiều instance thì mỗi instance nhớ riêng; chấp nhận được, vì cache chỉ để giảm tải chứ không đảm bảo nhất quán.
- (−) Lên 15.000 sản phẩm thì danh mục gốc (đã có cache) và từ khóa một chữ rất rộng vượt ngưỡng (140–224 ms). Khi đó xem lại (2), hoặc OpenSearch. Theo dõi ở TD-01.
