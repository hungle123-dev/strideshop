# CLAUDE.md

Hướng dẫn cho Claude Code khi làm việc trong repo này. Trả lời người dùng bằng **tiếng Việt**.

## Dự án

StrideShop — website bán giày và đồ thể thao, project cá nhân để luyện kỹ năng Software Engineer và làm portfolio. Backend Java 21 + Spring Boot 4 (modular monolith), frontend Next.js (từ M2). Dữ liệu sản phẩm là dữ liệu giả; **không** dùng tên, logo, ảnh, font của thương hiệu thật.

Làm theo mốc (M0…M9) và sprint. Trạng thái hiện tại xem ở README ("Trạng thái") và kế hoạch mốc đang làm ở `docs/sprints/m<N>-plan.md`. Story có mã (`CAT-05`, `WEB-03`…) và SP, định nghĩa trong kế hoạch mốc và `docs/13-roadmap-backlog.md`.

## Lệnh

Chạy từ `backend/` (trừ docker compose chạy từ gốc repo). Docker phải đang chạy: integration test dùng Testcontainers.

```bash
docker compose -f infra/docker/docker-compose.yml up -d    # PostgreSQL 16 ở localhost:55432, Mailpit ở :1025 (SMTP) / :8025 (web), SeaweedFS (kho ảnh S3) ở :8333, RabbitMQ ở :5672 / :15672 (web)
./mvnw verify                 # mọi thứ CI chạy ở job verify: format, unit, IT, ArchUnit, JaCoCo ≥ 80%
./mvnw spotless:apply         # format (google-java-format AOSP); verify đỏ nếu quên
./mvnw test -Dtest=MoneyTest -Djacoco.skip=true                              # một unit test
./mvnw verify -Dtest=none -Dsurefire.failIfNoSpecifiedTests=false \
  -Dit.test=CategoryTreeIT -Djacoco.skip=true -Dspotless.check.skip=true     # một IT
./mvnw test-compile org.pitest:pitest-maven:mutationCoverage                 # mutation (job CI riêng)
./mvnw spring-boot:run -Dspring-boot.run.profiles=local        # API ở :8080, Swagger UI /swagger-ui.html
./mvnw spring-boot:run -Dspring-boot.run.profiles=local,seed   # lần đầu: seed 1.500 sản phẩm (DB trống mới chạy)
```

Máy dev có PostgreSQL cài sẵn chiếm 5432/5433, nên compose dùng **55432** (`POSTGRES_PORT`). Máy local có thể là JDK mới hơn 21; CI dùng **JDK 21** — đừng dùng API sau Java 21.

## Kiến trúc backend

Modular monolith, gói `com.strideshop.<module>`: `catalog`, `inventory`, `cart`, `ordering`, `payment` (thanh toán, hoàn tiền, [ADR-0012](docs/adr/0012-payment-module.md)), `pricing`, `identity` (tài khoản, đăng nhập), `customer` (sổ địa chỉ), `search` (read model PLP, [ADR-0008](docs/adr/0008-search-read-model.md)); `common` dùng chung; `devseed` là công cụ sinh dữ liệu dev, không phải module nghiệp vụ.

Mỗi module theo **cùng một khuôn** ([ADR-0007](docs/adr/0007-lean-hexagonal-style.md)) — chi tiết ở [docs/14](docs/14-backend-structure-conventions.md), file mẫu ở [docs/15](docs/15-backend-code-templates.md):

```
<module>/domain/{model,event,exception,service}        Java thuần + Lombok, không Spring/JPA
<module>/application/{dto,port/driving,port/driven,service}
<module>/infrastructure/{adapter,persistence/{entity,repository},restapi/{uidto,uidto/response},event}
```

Luật (ArchUnit kiểm tra ở `ArchitectureTest`; **thêm module mới vào danh sách `MODULES`**):
- `infrastructure → application → domain`; domain không import Spring/Jakarta.
- Module khác chỉ được dùng qua `application` của nhau; infrastructure chỉ được nghe `domain.event` của module khác.

Quy ước cần nhớ:
- Aggregate là class + Lombok (`@Getter`, `@NoArgsConstructor(PROTECTED)`), dựng lại từ DB qua `private static rehydrate(...)` có `@Builder`. Id là `UUID` do domain sinh. Không dùng record cho model.
- Kiểm tra đầu vào bằng `Preconditions` chỉ ở factory/method nghiệp vụ. Mỗi lỗi nghiệp vụ một exception class có `code` ổn định, kế thừa `ValidationException` (400) / `ResourceNotFoundException` (404) / `ResourceConflictException` (409) / `UnprocessableException` (422) / `ServiceUnavailableException` (503: tạm thời chưa trả lời được, gọi lại sau).
- Mặc định ghi aggregate bằng JPA (entity ở `persistence/entity`, adapter **tự map** entity ↔ domain, không class mapper). Truy vấn đọc phức tạp dùng `JdbcClient`. Các ngoại lệ ghi SQL nằm ở [14 §5.5](docs/14-backend-structure-conventions.md#55-persistence). Riêng `cart.wishlist_item` chỉ `WishlistJdbcAdapter` ghi để gộp theo khóa và giữ thời điểm lưu cũ.
- Controller luôn trả `ResponseEntity`; đổi View sang `uidto/response/…Response.from(view)`; bọc `UIApiResponse { data }` (một đối tượng/danh sách) hoặc `UIPageResponse` (phân trang). `page` đếm từ 1, `UIPageRequestInput` đổi sang 0 và kẹp cỡ trang. Lỗi luôn là `application/problem+json` do `GlobalExceptionHandler` tạo — module không viết handler riêng.
- Thời gian lấy từ bean `Clock` (UTC), không gọi `Instant.now()` trần.
- **Trước khi viết loại file nào, mở mẫu ở [docs/15](docs/15-backend-code-templates.md) và file cùng loại ở module đã có**, kể cả phần dùng chung (phân trang, response, seed). Docs mâu thuẫn với code thì nêu ra cho người dùng chọn, không lặng lẽ theo một bên. Lựa chọn riêng và lý do ở [docs/15 §6](docs/15-backend-code-templates.md#6-lựa-chọn-riêng-và-lý-do). Không chép code hay nhắc tên dự án của công ty, khách hàng trong repo.

## Database

- Flyway là nguồn sự thật của schema: `backend/src/main/resources/db/migration/V<n>__<mô_tả>.sql`, **không sửa migration đã merge**, thêm file mới. Hibernate chỉ `validate`.
- Mỗi module một schema PostgreSQL (`catalog`, `inventory`, …). Không JOIN chéo module, trừ read model `search` (ADR-0008).
- Thêm index phải có số đo `EXPLAIN (ANALYZE, BUFFERS)` trước/sau, ghi ở `docs/perf/`.

## Test

- Unit: `*Test`. Integration: `*IT`, gắn `@IntegrationTest` (một context + một container PostgreSQL dùng chung). Controller: `@WebMvcTest` + `MockMvcTester` (Boot 4: `org.springframework.boot.webmvc.test.autoconfigure`), `@MockitoBean`.
- IT ghi bằng JPA rồi đọc bằng JDBC thì phải `entityManager.flush()` trước.
- Ngưỡng: JaCoCo ≥ 80% (unit + IT gộp), PIT domain ≥ 80%. Mỗi mã lỗi mới phải có test.
- Phần cốt lõi (domain, reserve tồn kho, idempotency, lọc ↔ URL, optimistic cart) người dùng muốn tự hiểu từng dòng: giải thích rõ, không chỉ sinh code ([13 §6](docs/13-roadmap-backlog.md#6-dùng-ai-coding-tools-có-kiểm-soát)).

## Quy trình làm một story

1. Bám đúng phạm vi story trong kế hoạch mốc. Việc ngoài kế hoạch thì ghi vào backlog/nợ kỹ thuật, **không tự đề xuất thêm tính năng hay refactor**.
2. Nhánh từ `main`: `feat/<mô-tả>`, `fix/…`, `chore/…`, `docs/…`.
3. Code + test; `./mvnw spotless:apply` rồi `./mvnw verify` xanh trước khi commit.
4. Cập nhật docs cùng PR: ma trận truy vết [02 §8](docs/02-srs.md#8-ma-trận-truy-vết-mẫu), `CHANGELOG.md` mục `[Unreleased]`, trạng thái story trong `docs/sprints/m<N>-plan.md`, docs thiết kế liên quan (05 DB, 06 API, 14/15 khuôn code, ADR nếu quyết định khó đảo ngược).
5. Commit theo Conventional Commits kèm mã story: `feat(catalog): add product detail page API (CAT-04)`.
6. Push, mở PR, chờ CI xanh (mọi PR chạy đủ check, kể cả PR chỉ sửa docs, [10 §1](docs/10-devops.md#1-quy-trình-git)), **gộp bằng rebase** (`gh pr merge <n> --rebase --delete-branch`), không merge commit, không squash.

Quy tắc khác:
- `main` chỉ nhận thay đổi qua PR có check xanh (branch protection); hook `.githooks/pre-push` chặn push thẳng từ máy dev (`git config core.hooksPath .githooks`). Không `--no-verify`.
- **Không** thêm dòng `Co-Authored-By: Claude` hay "Generated with Claude Code" vào commit/PR.
- Người dùng nói "tôi review" → mở PR, chờ CI, **không merge**. Nói "đừng commit để tôi review" → để thay đổi chưa commit trên nhánh mới.
- PR xếp chồng: merge PR gốc **không** kèm `--delete-branch` (GitHub sẽ đóng PR con). Merge xong thì `git rebase --onto origin/main <tip cũ>` nhánh con, force-push, `gh pr edit --base main`, rồi mới xóa nhánh gốc.
- Phát hành cuối mốc (`REL-xx`): chốt CHANGELOG `[x.y.z] - ngày`, version trong `backend/pom.xml`, trạng thái ở README/13/m-plan, PR `chore(release): vX.Y.Z`, rồi tag có chú thích + `gh release create`.

## Môi trường Windows

Shell là Git Bash/PowerShell trên Windows. Với `docker exec` dùng đường dẫn Linux trong Git Bash cần `MSYS_NO_PATHCONV=1`. Đường dẫn repo có ký tự tiếng Việt (`Đại học`) — luôn đặt trong dấu nháy.

## Bản đồ tài liệu

Bắt đầu ở [docs/README.md](docs/README.md). Hay dùng: 02 yêu cầu (FR/NFR/BD, ma trận truy vết), 03 domain, 05 database, 06 API, 07 frontend, 09 test + Definition of Done, 13 roadmap + backlog + nợ kỹ thuật, 14 cấu trúc backend, 15 template code, `adr/` quyết định kiến trúc, `sprints/` kế hoạch + retro từng mốc, `perf/` số đo hiệu năng.
