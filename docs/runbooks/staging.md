# Runbook staging

Dựng, deploy, rollback, backup, khôi phục (INF-10) và theo dõi (INF-11) staging. Làm từ trên xuống thì có một staging mới từ VPS trống. Mọi file nằm ở [`infra/staging/`](../../infra/staging/), trên máy chủ là `/opt/strideshop`.

```
Internet ──80/443──► nginx ─┬─ /api/v1/* ──► backend ──► postgres
                            ├─ /mail ──────► mailpit        │
                            └─ còn lại ────► frontend       └─ backup mỗi đêm ──► R2
                     certbot (gia hạn chứng chỉ)
```

Trên máy chủ, mọi lệnh compose cần hai file biến. Đặt alias cho ngắn, các lệnh dưới đây dùng `dc`:

```bash
alias dc='docker compose --env-file .env --env-file images.env'    # chạy trong /opt/strideshop
```

| File chỉ có trên máy chủ | Chứa gì |
|---|---|
| `.env` (quyền 600) | Tên miền, mật khẩu DB, khóa JWT, key Stripe, key R2. Mẫu: [`.env.example`](../../infra/staging/.env.example). Giữ một bản trong trình quản lý mật khẩu: mất máy chủ thì cần nó để dựng lại |
| `images.env` | `BACKEND_IMAGE`, `FRONTEND_IMAGE` theo digest. **Deploy và rollback chỉ là sửa file này** |
| `nginx/htpasswd` | Tài khoản basic auth (mật khẩu đã băm) |

## 1. Chuẩn bị

1. **VPS** Ubuntu 24.04, 2 vCPU, 4 GB RAM, 40 GB đĩa, có IPv4. Lúc rảnh cả hệ thống dùng khoảng 530 MB, tổng giới hạn các container là 2,7 GB.
2. **Domain**, DNS ở Cloudflare: bản ghi `A` (`staging`, hoặc tên khác, miễn khớp `DOMAIN` trong `.env`) trỏ về IP của VPS, bật **Proxied** (mây cam) **ngay từ lúc tạo**: để DNS only dù chỉ một lúc thì IP đã có thể bị các trang lưu lịch sử DNS ghi lại.
   - **SSL/TLS → Full (strict)**. *Flexible* gây vòng lặp chuyển hướng, vì nginx luôn đưa cổng 80 sang HTTPS.
   - **Always Use HTTPS** của Cloudflare: tắt. nginx đã tự chuyển hướng, và Let's Encrypt cần vào được cổng 80.
   - Tường lửa của nhà cung cấp VPS: cổng 80, 443 chỉ nhận từ [dải IPv4 của Cloudflare](https://www.cloudflare.com/ips-v4), để không ai đi vòng qua Cloudflare. ufw không chặn được việc này vì cổng Docker mở đi vòng qua nó.
   - nginx lấy IP khách từ `CF-Connecting-IP`, chỉ tin khi kết nối đến từ các dải đó (`nginx/templates/cloudflare.conf.template`). Cloudflare đổi dải IP thì sửa cả file này và tường lửa.
3. **R2**, hai bucket, mỗi bucket một API token *Object Read & Write* chỉ trên bucket đó:
   - Backup: riêng tư.
   - Ảnh sản phẩm (ADM-02): bật đọc công khai (custom domain, hoặc địa chỉ `r2.dev` cho bản thử) và điền vào `IMAGE_ORIGIN_URL`. Đặt CORS policy, thiếu nó thì trình duyệt không tải ảnh lên được:

     ```json
     [{ "AllowedOrigins": ["https://staging.<domain>"], "AllowedMethods": ["PUT"], "AllowedHeaders": ["content-type"], "MaxAgeSeconds": 3600 }]
     ```

     Dựng xong thì thử tải một ảnh thật lên: test tự động chạy với SeaweedFS, chưa chạy với R2.
4. **Stripe** (chế độ test): endpoint `https://staging.<domain>/api/v1/webhooks/stripe`, sự kiện `payment_intent.succeeded`, `payment_intent.payment_failed`. Lấy `whsec_…` của endpoint này, khác với cái của `stripe listen`.

## 2. Dựng máy chủ

Đăng nhập `root` lần đầu, đã gắn SSH key lúc tạo VPS:

```bash
apt update && apt -y upgrade
curl -fsSL https://get.docker.com | sh
adduser --disabled-password --gecos "" deploy
usermod -aG docker deploy                 # nhóm docker mạnh ngang root: giữ key của user này như key root
install -d -m 700 -o deploy -g deploy /home/deploy/.ssh
install -m 600 -o deploy -g deploy ~/.ssh/authorized_keys /home/deploy/.ssh/authorized_keys
install -d -m 750 -o deploy -g deploy /opt/strideshop
ufw allow OpenSSH && ufw allow 80/tcp && ufw allow 443/tcp && ufw --force enable
```

Mở một cửa sổ khác, chắc chắn `ssh deploy@<ip>` vào được, rồi mới khóa đăng nhập bằng mật khẩu và bằng root:

```bash
printf 'PasswordAuthentication no\nPermitRootLogin no\n' > /etc/ssh/sshd_config.d/00-strideshop.conf
sshd -t && systemctl reload ssh
```

Cổng do Docker mở **đi vòng qua ufw**. Vì vậy compose chỉ mở cổng của nginx; không thêm `ports:` cho PostgreSQL.

## 3. Chạy lần đầu

Từ máy dev, chép file lên (không kèm `.env`, vì git không có nó):

```bash
# autocrlf=false: không có nó thì Git trên Windows đổi sang CRLF, script và .env hỏng trên Linux
git -c core.autocrlf=false archive HEAD:infra/staging | ssh deploy@<ip> 'tar -x -C /opt/strideshop'
```

Trên máy chủ, bằng user `deploy`, trong `/opt/strideshop`:

```bash
cp .env.example .env && chmod 600 .env && nano .env        # lệnh tạo khóa, mật khẩu ghi trong file
printf 'demo:%s\n' "$(openssl passwd -apr1)" > nginx/htpasswd   # hỏi mật khẩu basic auth
```

`htpasswd` phải có **trước** lần `up` đầu tiên: thiếu file thì Docker tạo một thư mục cùng tên và nginx lỗi.

Lấy digest ở phần Summary của run `backend`, `frontend` gần nhất trên `main`, ghi vào `images.env`:

```
BACKEND_IMAGE=ghcr.io/hungle123-dev/strideshop-backend@sha256:…
FRONTEND_IMAGE=ghcr.io/hungle123-dev/strideshop-frontend@sha256:…
```

```bash
docker login ghcr.io -u hungle123-dev      # mật khẩu: token (classic) chỉ có quyền read:packages
bash scripts/init-cert.sh --dry-run        # thử; lỗi thì thường do DNS chưa trỏ tới hoặc cổng 80 bị chặn
bash scripts/init-cert.sh
dc pull && dc up -d --wait                 # lần đầu sinh 1.500 sản phẩm giả
```

Kiểm từ **máy dev**, qua internet:

```bash
BASE_URL=https://staging.<domain> BASIC_AUTH='demo:<mật khẩu>' bash infra/staging/scripts/smoke.sh
```

Đủ 14 dòng `ok` là xong. Bật backup ở §6, theo dõi ở §7.

## 4. Deploy và rollback bằng tay

Làm tay vài lần trước khi viết job: job chỉ gõ lại đúng các lệnh này.

```bash
bash scripts/backup.sh                     # bản mới có migration thì backup trước
cp images.env images.previous.env
nano images.env                            # đổi digest của phần cần deploy, giữ nguyên dòng kia
dc pull -q backend frontend
dc up -d --wait --wait-timeout 180         # mã khác 0: container mới không healthy
```

Sau đó chạy `smoke.sh`. Hỏng ở bất kỳ bước nào thì quay về:

```bash
cp images.previous.env images.env
dc up -d --wait --wait-timeout 180
```

- Image cũ còn trên máy nên rollback không phải tải. Đo ở máy dev (2026-12-16): 17 giây tới khi healthy, 19 giây kể cả smoke.
- **Rollback không quay ngược migration.** Migration phải tương thích với bản code trước đó ([10 §6](../10-devops.md#6-chiến-lược-deploy--rollback)).
- Một instance nên API gián đoạn trong lúc backend khởi động lại (khoảng 15 giây ở máy dev).
- Container cũ được tắt êm: làm nốt request đang chạy (tối đa 20 giây) và việc nền như gửi email (tối đa 10 giây), nên `dc up` có thể đứng chờ một lúc. `stop_grace_period` phải dài hơn tổng đó, nếu không Docker giết app giữa chừng.
- Sửa file trong `nginx/` thì phải `dc up -d --force-recreate nginx`: compose không nhận ra nội dung file mount đã đổi.

## 5. Job `deploy-staging`

⬜ Chưa có. Phần cốt lõi, **chủ dự án tự viết** (M5 plan INF-10). Việc job phải làm:

1. Chạy trong `backend.yml`, `frontend.yml`, chỉ trên `main`, `needs: [image, smoke, scan]`: image chưa qua kiểm tra thì không lên.
2. Nhận `needs.image.outputs.digest`, chỉ đổi dòng của mình trong `images.env`. Hai image có thể khác commit.
3. Hai workflow không được deploy cùng lúc: chung một `concurrency.group` cho job, `cancel-in-progress: false`.
4. SSH bằng key riêng của job, kiểm host key bằng `known_hosts` đã ghim. Không dùng `StrictHostKeyChecking=no`.
5. Đăng nhập GHCR trên máy chủ bằng `GITHUB_TOKEN` của run (`packages: read`), truyền qua stdin, không đặt trên dòng lệnh.
6. Làm đúng các bước ở §4, rồi chạy `smoke.sh` từ runner. Bước nào hỏng thì trả `images.env` cũ, `up` lại, và job đỏ.
7. Rollback: `workflow_dispatch` nhận digest, đi cùng các bước đó.

Secret cho job: `STAGING_HOST`, `STAGING_SSH_KEY`, `STAGING_KNOWN_HOSTS`, `STAGING_BASIC_AUTH`. Đặt ở **repository secrets**: GitHub gói Free không cho repo private dùng Environment (cùng lý do với TD-04). Secret của app không lên GitHub, chỉ nằm ở `.env` trên máy chủ.

**Diễn tập rollback** (NFR-OPS-01, dưới 5 phút): ⬜ chưa làm trên staging. Ghi ngày, thời gian, digest vào đây.

## 6. Backup và khôi phục

Bật backup lúc 02:17 giờ Việt Nam, trước hai job dọn dẹp (CART-06). Đồng hồ máy chủ là UTC:

```bash
echo '17 19 * * * deploy bash /opt/strideshop/scripts/backup.sh >> /opt/strideshop/backups/backup.log 2>&1' \
  | sudo tee /etc/cron.d/strideshop-backup
```

Chạy dòng trên bằng `root` (user `deploy` không có sudo), và chạy tay `bash scripts/backup.sh` một lần trước để thư mục `backups/` có sẵn. Giữ 14 ngày trên R2, 3 ngày trên máy. Cảnh báo khi backup hỏng: §7. Chi tiết lỗi ở `backups/backup.log`.

**Thử khôi phục**, mỗi tháng một lần. Không đụng tới DB đang chạy:

```bash
bash scripts/restore.sh            # tải bản mới nhất từ R2, dựng DB strideshop_restored, in số dòng của hai DB
```

**Khôi phục thật**, sau khi đã chạy lệnh trên và thấy số dòng hợp lý:

```bash
dc stop backend
dc exec -T postgres psql -U app -d postgres -v ON_ERROR_STOP=1 \
  -c 'ALTER DATABASE strideshop RENAME TO strideshop_broken' \
  -c 'ALTER DATABASE strideshop_restored RENAME TO strideshop'
dc up -d --wait backend
```

DB hỏng vẫn còn tên `strideshop_broken` để tìm nguyên nhân, xong thì `dropdb`. Dữ liệu ghi sau bản backup là mất: tối đa 24 giờ.

| Lần thử | Ở đâu | Kết quả |
|---|---|---|
| 2026-12-16 | Máy dev, kho S3 giả (SeaweedFS) | 1.500 sản phẩm, 2,4 MB, khôi phục 4 giây |
| 2026-12-17 | Staging, R2 | 1.500 sản phẩm, 2 tài khoản, 1 đơn, migration 28: khớp DB đang chạy. 2,4 MB, khôi phục 3 giây |

## 7. Theo dõi

### 7.1. Kiểm tra còn sống, từ bên ngoài

Đang dùng UptimeRobot (từ 2026-12-17), kiểm tra `readiness`. Dịch vụ kiểm tra phải nằm **ngoài** VPS: VPS chết thì thứ chạy trên nó cũng chết theo.

1. Tạo tài khoản basic auth riêng cho dịch vụ này, để đổi hay thu lại mà không đụng tới tài khoản `demo`. nginx nhận ngay, không cần khởi động lại:

   ```bash
   printf 'uptime:%s\n' "$(openssl passwd -apr1)" >> nginx/htpasswd
   ```

2. Ở một dịch vụ uptime miễn phí cho phép basic auth, tạo hai kiểm tra, 5 phút một lần, timeout ít nhất 10 giây, báo qua email:

   | URL | Trả lời câu hỏi |
   |---|---|
   | `https://staging.<domain>/actuator/health/readiness` | Backend và DB có phục vụ được không |
   | `https://staging.<domain>/` | Trang web có mở được không. Kiểm tra trên không thấy lỗi của frontend |

3. Thử cảnh báo một lần: `dc stop backend`, chờ thư báo, rồi `dc start backend`. Ghi ngày bắt đầu đếm NFR-AVAIL-01 (≥ 99,5% trong 30 ngày, tức ngừng tối đa 3,6 giờ): **2026-12-17**, sau khi thử tắt backend và nhận được email báo Down.

Readiness trả 200 là phục vụ được; 503 là app đang chạy nhưng mất DB, hoặc đang tắt; 502, 504 là app không chạy.

### 7.2. Backup có chạy không

Backup hỏng thì không ai thấy, vì cửa hàng vẫn chạy. Nên làm ngược lại: `backup.sh` gọi một địa chỉ **sau khi thành công**, và dịch vụ bên kia báo khi quá hạn mà chưa ai gọi. Cách này bắt được cả trường hợp cron không chạy hoặc máy chủ chết.

Tạo một check chu kỳ 1 ngày, trễ cho phép 2 giờ ở một dịch vụ kiểu "cron monitoring", điền địa chỉ vào `BACKUP_PING_URL` trong `.env`, chạy tay `bash scripts/backup.sh` và xem check đổi sang xanh.

### 7.3. Tìm nguyên nhân

Log của backend mỗi dòng là một JSON. Mã request nằm ở header `X-Request-Id` của mọi response API và ở `requestId` trong body lỗi; lọc theo mã đó ra mọi dòng log của request, kể cả việc nền nó gọi:

```bash
dc logs --no-log-prefix --since 24h backend | grep '<requestId>'
dc logs --no-log-prefix --since 1h backend | grep '"level":"ERROR"'
```

Request chạy bình thường mà không có sự kiện nghiệp vụ nào (xem sản phẩm) thì không có dòng log.

Số đo chỉ xem được từ trong máy chủ, nginx không chuyển `/actuator/prometheus`:

```bash
dc exec -T backend wget -qO- http://127.0.0.1:8080/actuator/prometheus > metrics.txt
grep hikaricp_connections metrics.txt                 # active bằng max và pending > 0: thiếu kết nối DB
grep 'http_server_requests_seconds_count' metrics.txt # số request theo route và mã trả lời
```

Đây là số cộng dồn từ lúc app khởi động; chưa có gì lưu lại theo thời gian (Prometheus, Grafana ở M8). Muốn biết một khoảng thời gian thì lấy hai lần rồi trừ.

## 8. Khi có sự cố

| Thấy gì | Xem gì |
|---|---|
| 502 ở `/api/v1` | `dc ps`, `dc logs --tail 100 backend`. Ngay sau deploy thì chờ backend khởi động xong |
| Backend khởi động lại liên tục | Log báo biến nào thiếu hoặc sai, thường là `JWT_PRIVATE_KEY` |
| nginx không lên, `cannot load certificate` | Chưa chạy `init-cert.sh` |
| Chứng chỉ sắp hết hạn | `dc logs certbot`; thử `dc exec certbot certbot renew --dry-run` |
| Stripe báo webhook 400 | `STRIPE_WEBHOOK_SECRET` phải là của endpoint staging |
| Đầy đĩa | `docker image prune -a --filter until=168h` (xóa image không dùng, cũ hơn 7 ngày) |
