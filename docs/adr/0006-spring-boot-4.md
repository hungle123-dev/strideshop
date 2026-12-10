# ADR-0006: Spring Boot 4.x làm nền tảng backend

- Trạng thái: Accepted
- Ngày: 2026-12-11
- Liên quan: INF-05, [M1 plan §2 D-1](../sprints/m1-plan.md#2-quyết-định-cần-chốt-đầu-m1), [04-architecture](../04-architecture.md)

## Bối cảnh
- Các tài liệu viết trước M0 ghi "Spring Boot 3.x". Khi bắt đầu M1 (2026-12-11), bản ổn định mới nhất là **Spring Boot 4.2.0** (Spring Framework 7.1, Jakarta EE 11, Jackson 3).
- Code M0 đã dùng **JUnit 6.1.3**, AssertJ 3.27.7, maven-compiler 3.16.0, surefire 3.6.1. Boot 4.2.0 quản lý **đúng các phiên bản này**, còn Boot 3.5 dùng JUnit 5.
- Thư viện cần cho M1 đều đã có bản cho Boot 4: springdoc-openapi 3.x, Testcontainers 2.x (Boot quản lý 2.0.5), Flyway (Boot quản lý 12.x), driver PostgreSQL.
- Chưa có dòng code Spring nào: đổi phiên bản bây giờ không tốn gì, đổi sau khi có hàng chục adapter thì tốn.

## Các lựa chọn đã cân nhắc
1. **Spring Boot 3.5** — (+) nhiều tài liệu, ví dụ trên mạng nhất. (−) phải hạ JUnit về 5 hoặc tự quản lý xung đột JUnit 6; dòng 3.x sắp hết hỗ trợ mã nguồn mở; nâng lên 4 sau này là một lần migration lớn (Jackson 3, module starter mới).
2. **Spring Boot 4.2** — (+) khớp JUnit 6 sẵn có, được hỗ trợ lâu hơn, học đúng phiên bản thị trường sẽ dùng. (−) starter được tách nhỏ (`spring-boot-starter-webmvc` thay `-web`), package test đổi (ví dụ `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`), nhiều bài viết cũ không còn đúng nguyên văn.

## Quyết định
Chọn (2): `spring-boot-starter-parent` **4.2.x** làm parent của `backend/pom.xml`; để Boot quản lý phiên bản JUnit, AssertJ, Mockito, Testcontainers, Flyway, driver và plugin compiler/surefire/failsafe — chỉ ghim những gì Boot không quản lý (ArchUnit, JaCoCo, Spotless, PIT). Dependabot cập nhật parent như mọi dependency khác.

Quy ước kèm theo:
- Dùng starter mới của Boot 4 (`spring-boot-starter-webmvc`, `spring-boot-starter-webmvc-test`…), không dùng tên cũ đã deprecated.
- Domain vẫn **không** phụ thuộc Spring (ArchUnit `domainIsFrameworkFree`); đổi phiên bản Spring không được chạm vào `..domain..`.

## Hệ quả
- (+) Bỏ được phần tự ghim JUnit/AssertJ/plugin trong pom; một nguồn phiên bản duy nhất.
- (+) Virtual threads (Java 21) bật bằng `spring.threads.virtual.enabled`, đúng [04](../04-architecture.md).
- (−) Ví dụ trên mạng viết cho Boot 3 cần đối chiếu với [hướng dẫn migration Boot 4](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide) trước khi chép.
- Xem lại khi: một thư viện cần thiết (ví dụ ShedLock ở M3, client OpenSearch ở M6) chưa hỗ trợ Boot 4 — khi đó ghi ADR mới thay vì hạ phiên bản cả dự án.
