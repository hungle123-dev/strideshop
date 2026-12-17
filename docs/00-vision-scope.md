# 00 — Tầm nhìn và phạm vi (Vision & Scope)

| | |
|---|---|
| **Trạng thái** | Draft v0.1 |
| **Chủ sở hữu** | Bạn (vai trò: Product Owner + Tech Lead + Dev) |
| **Đọc trước** | [G2.01 SDLC](file:///D:/LearningSE/Lessons/gd2-quy-trinh/01-sdlc.md), [G2.03 Yêu cầu](file:///D:/LearningSE/Lessons/gd2-quy-trinh/03-yeu-cau.md) |

## 1. Bối cảnh

Các website bán lẻ thể thao lớn (adidas, Nike…) là ví dụ rất tốt để luyện kỹ năng SWE vì chúng có đủ mọi bài toán "khó" ở dạng thu nhỏ:

- **Catalog lớn, nhiều biến thể**: một mẫu giày có hàng chục màu, mỗi màu hàng chục size. Đây là bài toán mô hình dữ liệu (product → variant → SKU).
- **Tìm kiếm và lọc nhiều chiều**: lọc theo size, màu, môn thể thao, giá, bộ sưu tập… là bài toán query, index, search engine.
- **Tồn kho theo size**: "Only a few sizes left" là bài toán concurrency và locking khi nhiều người cùng mua đôi cuối.
- **Khuyến mãi phức tạp**: giảm %, giá gốc gạch ngang, "excluded from most promotions" là bài toán rule engine (Strategy pattern).
- **Thành viên và điểm thưởng** (adiClub): tích điểm, hạng thành viên là bài toán event-driven.
- **Drop / flash sale**: sản phẩm giới hạn mở bán cùng lúc là bài toán system design, rate limiting, hàng đợi.

## 2. Tuyên bố tầm nhìn

> **Cho** người mua giày và đồ thể thao trực tuyến,
> **những người** muốn tìm nhanh đúng mẫu, đúng size, còn hàng, và thanh toán an toàn,
> **StrideShop** là một website thương mại điện tử
> **giúp** duyệt catalog theo nhiều tiêu chí, chọn biến thể (màu, size) rõ ràng, đặt hàng trong dưới 3 phút,
> **khác với** một demo CRUD thông thường, StrideShop được xây như một hệ thống thật: có kiến trúc rõ ràng, test, CI/CD, giám sát, và chịu được tải đột biến khi mở bán.

## 3. Mục tiêu (đo được)

### 3.1. Mục tiêu học tập (mục tiêu chính của project)

| Mã | Mục tiêu | Đo bằng |
|---|---|---|
| G-L1 | Áp dụng đủ 10 giai đoạn trong SWE Roadmap vào một sản phẩm | Mỗi giai đoạn có ít nhất 1 artefact trong repo (doc, code, test, pipeline…) |
| G-L2 | Viết backend Spring Boot theo kiến trúc phân tầng/hexagonal, có test | Coverage domain ≥ 80%, mutation score ≥ 80% |
| G-L3 | Triển khai được lên môi trường thật | Có URL staging chạy được, deploy tự động khi merge `main` |
| G-L4 | Có portfolio để phỏng vấn | README, kiến trúc, ADR, demo video 3 phút |

### 3.2. Mục tiêu sản phẩm (như một sản phẩm thật)

| Mã | Mục tiêu | Chỉ số |
|---|---|---|
| G-P1 | Khách tìm được sản phẩm nhanh | Trang danh sách p95 < 300 ms (server), LCP < 2.5 s |
| G-P2 | Đặt hàng dễ | Từ giỏ hàng tới đặt hàng thành công ≤ 4 bước, guest checkout được |
| G-P3 | Không bán quá số hàng tồn (oversell) | 0 đơn oversell trong load test 500 người cùng mua 10 đôi cuối |
| G-P4 | Ổn định | Availability 99.5% / tháng ở staging (SLO) |

## 4. Người dùng (Personas)

| Persona | Mô tả | Nhu cầu chính |
|---|---|---|
| **Khách vãng lai (Guest)** | Lướt xem, chưa có tài khoản | Duyệt, lọc, xem chi tiết, thêm giỏ, thanh toán không cần đăng ký |
| **Thành viên (Member)** | Đã đăng ký "StrideClub" | Lưu wishlist, địa chỉ, xem lịch sử đơn, tích điểm, ưu đãi thành viên |
| **Sneakerhead** | Săn hàng giới hạn | Nhận thông báo drop, mua cực nhanh lúc mở bán, công bằng (không bị bot giành) |
| **Nhân viên kho / CSKH (Staff)** | Vận hành | Xem/cập nhật trạng thái đơn, xử lý đổi trả |
| **Quản trị viên (Admin)** | Quản lý catalog, giá, khuyến mãi | CRUD sản phẩm/biến thể/tồn kho, tạo khuyến mãi, xem báo cáo |

## 5. Phạm vi

### 5.1. Trong phạm vi (In scope)

| Module | MVP (M1–M5) | Mở rộng (M6–M9, AI-1..AI-3) |
|---|---|---|
| Catalog | Danh mục, sản phẩm, biến thể màu/size, ảnh, badge (New, Best Seller) | Sản phẩm liên quan, "Complete the look", bộ sưu tập |
| Tìm kiếm & lọc | Lọc theo giới tính, loại, size, màu, giá; sắp xếp 4 kiểu | Full-text search, autocomplete, facet count |
| Giỏ hàng | Thêm/sửa/xóa, guest cart, gộp giỏ khi đăng nhập | Lưu giỏ dài hạn, nhắc giỏ bị bỏ quên |
| Thanh toán (Checkout) | Địa chỉ, phí ship cố định, thanh toán qua Stripe test / COD | Mã giảm giá, nhiều phương thức ship |
| Đơn hàng | Tạo đơn, theo dõi trạng thái, hủy đơn | Đổi trả (Returns), hoàn tiền một phần |
| Tài khoản | Đăng ký, đăng nhập, quên mật khẩu, địa chỉ | Đăng nhập Google (OAuth2), xác thực email |
| Wishlist | — (dời sang M6) | Thêm/xóa yêu thích; thông báo khi giảm giá |
| Đánh giá | Xem điểm trung bình (dữ liệu seed) | Viết review (đã mua, M6b), review có ảnh, "Size and fit" |
| Khuyến mãi | Giá sale theo SKU | Rule engine: % theo danh mục, ngưỡng đơn, loại trừ |
| Thành viên | — | Tích điểm, hạng thành viên |
| Admin | CRUD catalog, tồn kho, xem đơn | Dashboard doanh thu, quản lý khuyến mãi |
| Drop | — | Hàng đợi ảo, giới hạn mỗi khách 1 đôi, chống bot |
| AI | — | Tìm theo ý nghĩa, hỏi đáp chính sách (RAG), agent mua sắm, agent chăm sóc khách, agent phân tích cho admin |

Mốc của từng tính năng mở rộng, và những ý chưa xếp mốc: [lộ trình sau M6](sprints/roadmap-m6b-m9.md).

### 5.2. Ngoài phạm vi (Out of scope / Won't)

Ghi rõ để tránh "scope creep" (xem [G10.02](file:///D:/LearningSE/Lessons/gd10-ky-nang-mem/02-giao-tiep.md)):

- Đa quốc gia, đa tiền tệ, đa ngôn ngữ (chỉ 1 thị trường, 1 tiền tệ; có thể thêm i18n sau).
- Thanh toán bằng tiền thật, hóa đơn VAT thật, tích hợp đơn vị vận chuyển thật.
- Store Finder, app mobile native, tùy biến giày (customization).
- Gợi ý cá nhân hóa bằng ML theo hành vi người dùng (không có dữ liệu hành vi thật). Sản phẩm liên quan dùng rule đơn giản; tìm kiếm ngữ nghĩa thì trong phạm vi.
- Agent tự thanh toán, hoàn tiền, sửa giá.
- Nội dung blog/editorial (chỉ trang tĩnh mẫu).

## 6. Giả định và ràng buộc

| Loại | Nội dung |
|---|---|
| Ràng buộc | Một người làm, bán thời gian (~10–15 giờ/tuần). Ngân sách cloud ≈ 0 (free tier); gọi mô hình AI có trần chi phí mỗi ngày, mức chốt ở đầu AI-1. |
| Ràng buộc | Bắt buộc dùng Java/Spring Boot cho backend, Next.js cho frontend (mục tiêu học). Ngoại lệ: agent-service (AI-1) dùng Python, không chứa nghiệp vụ. |
| Giả định | Catalog ~1.500 sản phẩm, ~30.000 SKU (giống quy mô danh mục "Men's Shoes: 1447 items" quan sát được). |
| Giả định | Tải thường ~50 RPS; lúc drop đỉnh ~2.000 RPS trong 5 phút (giả lập bằng k6). |

## 7. Rủi ro

| Rủi ro | Ảnh hưởng | Giảm thiểu |
|---|---|---|
| Phạm vi quá lớn, bỏ dở giữa chừng | Cao | Làm theo mốc, mỗi mốc ra một bản chạy được. MVP phải xong trước khi làm Drop. |
| Over-engineering (microservices quá sớm) | Trung bình | Bắt đầu modular monolith ([ADR-0001](adr/0001-modular-monolith.md)) |
| Vướng bản quyền hình ảnh/thương hiệu | Trung bình | Dùng tên, logo, ảnh tự tạo hoặc ảnh free (Unsplash), ghi rõ "inspired by" |
| Concurrency bug ở tồn kho | Cao | TDD + load test riêng cho đặt hàng ([05](05-database-design.md) mục locking) |
