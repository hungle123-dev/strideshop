# ADR-0007: Cấu trúc và cách viết backend theo khuôn A1A-T-Pro

- Trạng thái: Accepted
- Ngày: 2026-12-11
- Liên quan: INF-07, [14 Cấu trúc source và convention](../14-backend-structure-conventions.md), thay phần convention domain của INF-06

## Bối cảnh
- Code M0 và INF-06 theo kiểu DDD "sách giáo khoa": bọc mọi id thành value object (`ProductId`, `OrderId`, `SkuId`…), getter kiểu record tự viết tay, `Objects.requireNonNull` ở gần mọi constructor, cấm Lombok trong domain, luật ArchUnit phân tầng kèm bộ fixture test riêng.
- Khi làm CAT-02 (lưu `Product` bằng JPA) cách viết này sinh thêm nhiều lớp (`restore(...)` 12 tham số, mapper static, `ConstraintViolations`…). Người phát triển đánh giá code khó đọc, khó cho người khác theo.
- Dự án A1A-T-Pro (module `ems`, `common`) cũng tách domain / application / infrastructure và tách JPA entity khỏi domain, nhưng viết thoải mái hơn: Lombok trong domain, id kiểu thường, một `rehydrate` + `@Builder` cho mỗi aggregate, adapter tự map, mỗi lỗi một exception class. Người phát triển thấy cách này dễ đọc và muốn dùng làm chuẩn.

## Các lựa chọn đã cân nhắc
1. **Giữ cách cũ, chỉ dọn CAT-02** — (+) không phải sửa code M0. (−) vẫn khó đọc; mỗi aggregate tiếp theo lặp lại cùng vấn đề.
2. **Khuôn thư mục kiểu Vira (CQRS đầy đủ: UseCase + Handler + Command + Facade mỗi thao tác)** — (+) rất đều. (−) 4 file cho mỗi thao tác, quá nặng cho dự án một người.
3. **Theo khuôn A1A (`ems` + `common`)** — (+) có mẫu thật để chép khi phân vân; ít boilerplate; vẫn giữ domain không dùng Spring/JPA nên test domain nhanh. (−) phải viết lại domain M0 và test (không đổi nghiệp vụ).

## Quyết định
Chọn (3). Cụ thể (chi tiết ở [14](../14-backend-structure-conventions.md)):
- Package: `<module>/domain/{model,event,exception,service}`, `<module>/application/{dto,port/driving,port/driven,service}`, `<module>/infrastructure/{adapter,persistence/{entity,repository},restapi/uidto,event}`; `common/` thay `shared/`.
- Aggregate là class + Lombok `@Getter`, `@NoArgsConstructor(PROTECTED)`, `@Builder` trên `private static rehydrate(...)`; factory nghiệp vụ dùng lại builder. Giá trị nhỏ bất biến vẫn là `record`.
- Id kiểu `UUID`, bỏ các record bọc id. Kiểm tra đầu vào bằng `Preconditions` chỉ ở factory / method nghiệp vụ.
- Lỗi nghiệp vụ: mỗi lỗi một class trong `domain/exception`, kế thừa `ValidationException` / `ResourceNotFoundException` / `ResourceConflictException` của `common`, giữ nguyên mã lỗi ở [06](../06-api-design.md).
- Domain event: record `…Event` implements `DomainEvent`, gom qua `AggregateRoot.registerEvent` / `pullDomainEvents`. Event chỉ mang kiểu thường (UUID, String, số) để listener ở module khác nghe được mà không import `domain.model`; ArchUnit cho phép `infrastructure` import `domain.event` của module khác và chặn phần còn lại.
- Template cho từng loại file: [docs/15](../15-backend-code-templates.md).
- Persistence: adapter tự map entity ↔ domain, không class mapper; truy vấn đọc phức tạp dùng `JdbcClient`.
- ArchUnit viết theo kiểu `EmsArchitectureTest`: vòng qua danh sách module, 6 luật; bỏ fixture test của luật.
- Format AOSP (4 khoảng trắng), thứ tự import như A1A.

## Hệ quả
- (+) Mọi aggregate cùng một hình dạng; CAT-02 trở lại thành entity + repository + adapter, không thêm lớp phụ.
- (+) Nghiệp vụ M0 giữ nguyên: 347 unit test và PIT 96% sau khi viết lại.
- (−) Lombok là dependency mới (chỉ lúc biên dịch). `@Builder` mở `builder()` public, nên code nghiệp vụ có thể tạo object không qua kiểm tra; quy ước: chỉ factory và adapter được gọi `builder()`.
- (−) Bỏ value object id thì trình biên dịch không còn bắt nhầm `orderId` với `skuId`; bù bằng tên tham số rõ ràng và test.
- Xem lại khi: có lỗi thật do nhầm id, hoặc `builder()` bị dùng sai chỗ nhiều lần — khi đó cân nhắc thêm luật ArchUnit.
