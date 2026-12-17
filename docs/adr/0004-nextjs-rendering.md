# ADR-0004: Chiến lược render Next.js theo loại trang

- Trạng thái: Accepted
- Ngày: 2026-12-10
- Liên quan: NFR-SEO-01, NFR-PERF-03, [07-frontend](../07-frontend.md)

## Bối cảnh
- PLP/PDP cần SEO và tải nhanh; giỏ hàng, checkout, tài khoản là riêng tư.
- Tồn kho thay đổi liên tục, giá/ảnh ít thay đổi.
- Catalog ~1.500 product × vài colorway → build tĩnh toàn bộ PDP mất thời gian nhưng khả thi.

## Các lựa chọn đã cân nhắc
1. **SPA thuần (CSR)** — (−) SEO kém, LCP chậm.
2. **SSR mọi trang** — (+) luôn mới; (−) tốn tài nguyên server, TTFB cao hơn khi tải lớn.
3. **Hỗn hợp theo loại trang**: SSG cho nội dung tĩnh, ISR cho Home/PDP, SSR cho PLP có filter, CSR cho trang riêng tư; dữ liệu biến động (tồn kho) fetch ở client.

## Quyết định
Chọn (3), bảng chi tiết ở [07-frontend §1](../07-frontend.md#1-bản-đồ-trang-và-chiến-lược-render). Backend gọi `POST /api/revalidate` (có secret) với tag `product:{code}` khi `ProductUpdated` để làm mới ISR ngay.

## Hệ quả
- (+) SEO tốt, trang công khai nhanh, tải lên backend thấp.
- (−) Phải quản lý cache/revalidate cẩn thận; dữ liệu trên PDP có thể trễ tối đa 10 phút nếu revalidate lỗi (chấp nhận được vì giá/tồn kho được kiểm tra lại ở cart/checkout).

> **Cập nhật 2026-12-17.** Quyết định giữ nguyên, cách làm mới cache thì khác: web gọi `POST /admin/products/{id}/refresh-shop` của Next sau khi admin lưu (WEB-15), quyền kiểm bằng token của admin chứ không bằng secret; backend không gọi sang web. Xem [07](../07-frontend.md#cache-với-cache-components-nextjs-16).
