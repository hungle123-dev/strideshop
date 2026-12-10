# ADR-0001: Modular monolith thay vì microservices

- Trạng thái: Accepted
- Ngày: 2026-12-10
- Liên quan: Vision §6, NFR-MAINT-01, [04-architecture](../04-architecture.md)

## Bối cảnh
- Một người phát triển, 10–15 giờ/tuần, ngân sách hạ tầng ≈ 0.
- Domain có ~10 bounded context; luồng checkout cần nhất quán mạnh giữa Ordering và Inventory.
- Mục tiêu học có cả microservices, nhưng ở mốc cuối (M9).

## Các lựa chọn đã cân nhắc
1. **Microservices ngay từ đầu** — (+) học distributed system sớm; (−) chi phí vận hành lớn (nhiều deploy, service discovery, distributed transaction/saga cho checkout), chậm ra tính năng, dễ bỏ dở.
2. **Monolith phân tầng truyền thống** (controller/service/repository toàn cục) — (+) nhanh; (−) ranh giới nghiệp vụ mờ, khó tách sau.
3. **Modular monolith** — 1 deployable, chia module theo bounded context với ranh giới được kiểm tra tự động.

## Quyết định
Chọn (3). Một Spring Boot app, package theo module (`catalog`, `inventory`, `ordering`…), giao tiếp qua `api` package và domain event; luật phụ thuộc kiểm tra bằng ArchUnit/Spring Modulith trong CI. Một PostgreSQL, mỗi module sở hữu bảng riêng.

## Hệ quả
- (+) Transaction cục bộ cho checkout, deploy đơn giản, refactor dễ.
- (+) Có đường tách service rõ ràng (module → service) khi có lý do.
- (−) Scale toàn khối, không scale riêng từng module.
- (−) Cần kỷ luật để không "đi tắt" qua ranh giới module.
- Xem lại khi: một module cần scale/công nghệ/chu kỳ deploy khác biệt có số liệu chứng minh (dự kiến `search`, `notification` ở M9).
