# ADR-0003: JWT access token ngắn hạn + refresh token xoay vòng trong cookie

- Trạng thái: Accepted
- Ngày: 2026-12-10
- Liên quan: FR-ACC-02, NFR-SEC-03, NFR-SCAL-01, [08-security](../08-security.md)

## Bối cảnh
- Backend phải stateless để scale ngang (NFR-SCAL-01).
- Frontend Next.js gọi API cả từ server (RSC) lẫn browser.
- Cần thu hồi phiên được (logout, đổi mật khẩu, nghi bị lộ).

## Các lựa chọn đã cân nhắc
1. **Session server-side (cookie `JSESSIONID`) + Spring Session Redis** — (+) thu hồi tức thì, đơn giản, an toàn; (−) phụ thuộc Redis cho mọi request, cần CSRF cho mọi API.
2. **JWT dài hạn trong localStorage** — (−) dễ bị lấy cắp qua XSS, không thu hồi được. Loại.
3. **JWT ngắn hạn (15') trong bộ nhớ + refresh token opaque, xoay vòng, lưu hash trong DB, gửi bằng cookie HttpOnly chỉ cho path `/api/v1/auth`**.

## Quyết định
Chọn (3). Ký JWT bằng khóa bất đối xứng (RS256/EdDSA), Spring Security Resource Server xác thực. Refresh token rotation + phát hiện dùng lại (thu hồi cả family).

## Hệ quả
- (+) API stateless; XSS không đọc được refresh token; thu hồi trong ≤ 15'.
- (−) Phức tạp hơn session; cần xử lý refresh ở client.
- (−) Endpoint `/auth/refresh` dùng cookie → cần `SameSite=Strict` + kiểm tra `Origin`.
- Đây là lựa chọn có chủ đích **để học**; (1) cũng là lựa chọn rất hợp lý cho sản phẩm thật — ghi nhận để trả lời khi phỏng vấn.
