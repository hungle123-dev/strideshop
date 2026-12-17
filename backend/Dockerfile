# syntax=docker/dockerfile:1
# Image backend (INF-08, M5 plan D-1, docs/10 §4). Build từ gốc backend/:
#   docker build -t strideshop-backend:local backend
# Stage 1 có JDK + Maven để build; image cuối chỉ có JRE và jar đã tách layer.

# ── Stage 1: build jar rồi tách layer ───────────────────────────────────
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /build

# pom.xml trước, mã nguồn sau: đổi code không phải tải lại thư viện. Thư viện nằm trong cache mount
# của BuildKit, không vào layer nào của image.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -ntp -q dependency:go-offline

COPY src src
# Test, format, coverage đã chạy ở CI (job verify); ở đây chỉ đóng gói.
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -ntp -q package -DskipTests -Dspotless.check.skip=true -Djacoco.skip=true \
 && java -Djarmode=tools -jar target/strideshop-backend-*.jar extract --layers --launcher --destination extracted

# ── Stage 2: runtime ────────────────────────────────────────────────────
# Alpine có sẵn wget (busybox) cho HEALTHCHECK. Không dùng distroless: không có shell thì không có
# HEALTHCHECK, mà staging chạy Docker Compose chứ không có probe của Kubernetes.
FROM eclipse-temurin:21-jre-alpine AS runtime

# Base image Temurin ra bản mới chậm hơn Alpine vá lỗi (openssl, busybox…): nâng gói hệ điều hành
# lúc build, để Trivy ở CI (INF-09) không chặn vì lỗi đã có bản sửa. CI luôn build lại stage này
# (no-cache-filters): lấy lớp này từ cache là nhận lại đúng các gói cũ.
RUN apk upgrade --no-cache

RUN addgroup -S app && adduser -S -G app -H -s /sbin/nologin app
WORKDIR /app

# Ít đổi trước, hay đổi sau: bản chỉ sửa code chỉ phải đẩy lại layer cuối (vài trăm KB).
COPY --from=build /build/extracted/dependencies/ ./
COPY --from=build /build/extracted/spring-boot-loader/ ./
COPY --from=build /build/extracted/snapshot-dependencies/ ./
COPY --from=build /build/extracted/application/ ./

# Không ghi gì xuống đĩa (ảnh ở object storage, log ra stdout), nên /app để root sở hữu, chỉ đọc.
USER app
EXPOSE 8080

# liveness: app còn sống, không hỏi DB (readiness mới hỏi). PORT đổi được như application.yml.
HEALTHCHECK --interval=15s --timeout=3s --start-period=90s --retries=3 \
  CMD wget -q -O /dev/null "http://127.0.0.1:${PORT:-8080}/actuator/health/liveness" || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "org.springframework.boot.loader.launch.JarLauncher"]
