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
| `nginx/htpasswd` | Tài khoản basic auth (mật khẩu đã băm), chỉ cho `/mail` và readiness. Trang web và API mở |

## 1. Chuẩn bị

1. **VPS** Ubuntu 24.04, 2 vCPU, 4 GB RAM, 40 GB đĩa, có IPv4. Lúc rảnh cả hệ thống dùng khoảng 650 MB (530 MB trước khi có RabbitMQ), tổng giới hạn các container là 3,1 GB.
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

     Dựng xong thì thử tải một ảnh thật lên: test tự động chạy với SeaweedFS, không chạy với R2. Đã thử trên staging ngày 2026-12-17.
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

Đủ 13 dòng `ok` là xong. Bật backup ở §6, theo dõi ở §7.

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

### Thêm RabbitMQ vào máy chủ đã dựng trước EVT-02

Làm **một lần**, trước hay sau khi backend mới lên đều được: chưa có RabbitMQ thì khách vẫn đặt được đơn, sự kiện chờ trong outbox.

```bash
# 1. máy chủ, trong /opt/strideshop
cp .env .env.bak && printf 'RABBITMQ_PASSWORD=%s\n' "$(openssl rand -hex 24)" >> .env
# 2. máy dev: chép lại infra/staging như §3 (không đụng tới .env, images.env)
# 3. máy chủ
dc up -d --wait
dc exec -T rabbitmq rabbitmqctl -q list_queues name messages consumers   # mỗi bên nhận 1 consumer
```

Thiếu `RABBITMQ_PASSWORD` thì mọi lệnh `dc` đều báo lỗi, kể cả deploy: đặt biến trước rồi mới chép file compose mới lên.

## 5. Job `deploy-staging`

[`deploy-staging.yml`](../../.github/workflows/deploy-staging.yml) chạy sau `smoke` và `scan` trong `backend.yml`, `frontend.yml`, chỉ trên `main`. Phần nào đổi thì deploy phần đó.

```
runner: mở cổng 22 cho IP của mình ─► ssh "deploy backend sha256:…" ─► smoke.sh qua internet ─► đóng cổng 22
                                            │                              └─ hỏng: ssh "rollback"
máy chủ (deploy.sh): backup (chỉ backend) ─► đổi images.env ─► pull ─► up --wait ─ hỏng: tự trả bản cũ
```

| Điều phải giữ | Làm bằng cách nào |
|---|---|
| Hai workflow không deploy chồng nhau (chung `images.env`) | Chung `concurrency: deploy-staging`, không hủy giữa chừng; `flock` trong `deploy.sh` cho lúc có người gõ tay |
| Lộ key SSH thì không mất máy chủ | Trong `authorized_keys`, key của job bị khóa vào `deploy.sh` (`restrict,command=…`). Nó chỉ đổi được digest hoặc rollback |
| Không có máy khác giả làm máy chủ | `known_hosts` ghim sẵn, `StrictHostKeyChecking yes` |
| Cổng 22 không mở cho cả internet | Rule `github-deploy` chỉ cho IP của runner, xóa ở cuối job kể cả khi job hỏng |
| Không lưu mật khẩu Azure, GHCR | Azure đăng nhập bằng OIDC; máy chủ kéo image bằng `GITHUB_TOKEN` của run, gửi qua stdin |

**Rollback:** Actions → `deploy-staging` → **Run workflow** trên `main`, chọn phần cần lùi, dán digest cũ (phần Summary của run trước). Hoặc trên máy chủ: `bash scripts/deploy.sh rollback`, về đúng `images.env` trước lần deploy gần nhất.

**Diễn tập rollback** (NFR-OPS-01, dưới 5 phút), bấm giờ từ lúc gọi job tới lúc job xong, gồm backup và smoke test 14/14:

| Ngày | Backend | Cả job | Riêng bước deploy |
|---|---|---|---|
| 2026-12-17, lùi | `365d3671…` → `2fa2b0f8…` | **85 giây** | 28 giây |
| 2026-12-17, tiến lại | `2fa2b0f8…` → `365d3671…` | 78 giây | 28 giây |

Hai bản này không khác migration. Khác thì xem lại §4 trước khi lùi.

`deploy.sh` trên máy chủ không tự cập nhật: sửa file trong `infra/staging/` thì phải chép lại như §3, kể cả `nginx/templates/`, rồi `dc up -d --force-recreate nginx`. Kiểm tra lệch bằng cách so `sha256sum` từng file với `git show HEAD:<file>` (TD-31).

### 5.1. Cài đặt một lần

1. Azure Cloud Shell (Bash), tạo danh tính cho GitHub, chỉ sửa được tường lửa của máy này:

   ```bash
   RG=rg-strideshop-staging; ID=github-deploy-staging; NSG=<tên NSG của máy>
   az identity create -g $RG -n $ID -l southeastasia
   az identity federated-credential create -g $RG --identity-name $ID -n github-main \
     --issuer https://token.actions.githubusercontent.com --audiences api://AzureADTokenExchange \
     --subject "repo:hungle123-dev@139353507/strideshop@1491417932:ref:refs/heads/main"
   az role assignment create --role "Network Contributor" \
     --scope "$(az network nsg show -g $RG -n $NSG --query id -o tsv)" \
     --assignee-object-id "$(az identity show -g $RG -n $ID --query principalId -o tsv)" \
     --assignee-principal-type ServicePrincipal
   ```

   `subject` phải khớp từng ký tự. Repo này dùng kiểu mới có ID; xem phần đầu đúng bằng `gh api repos/<owner>/<repo>/actions/oidc/customization/sub`.
2. Tạo cặp key SSH riêng, không passphrase. Thêm vào `~/.ssh/authorized_keys` của `deploy` một dòng: `restrict,command="bash /opt/strideshop/scripts/deploy.sh" ssh-ed25519 … github-deploy`.
3. Thêm tài khoản basic auth `ci` vào `nginx/htpasswd` như §7.1.
4. GitHub → Settings → Secrets and variables → Actions. Secret của app không lên GitHub, chỉ nằm ở `.env` trên máy chủ.

   | Loại | Tên |
   |---|---|
   | Secret | `STAGING_HOST`, `STAGING_SSH_KEY`, `STAGING_KNOWN_HOSTS`, `STAGING_BASIC_AUTH` (`ci:<mật khẩu>`) |
   | Variable | `STAGING_URL`, `STAGING_AZURE_RESOURCE_GROUP`, `STAGING_AZURE_NSG`, `STAGING_AZURE_TENANT_ID`, `STAGING_AZURE_SUBSCRIPTION_ID`, `STAGING_AZURE_CLIENT_ID` |

   Thiếu `STAGING_AZURE_CLIENT_ID` thì job tự bỏ qua: xóa biến này là tắt tự động deploy.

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
| Khách không nhận xác nhận, hoặc log có `outbox.event.gave-up` / `event.delivery.gave-up` | [Sự kiện giao không được](#sự-kiện-giao-không-được) |
| Log có `payment.refund.gave-up` | Stripe hoàn hỏng 3 lần cho một PaymentIntent (REV-08). Mở PaymentIntent đó trên Stripe Dashboard xem lý do (`failure_reason`), hoàn tay ở đó. Hoàn xong thì job tự thấy lần `succeeded` ở lượt sau và ghi đơn "Đã hoàn tiền" |
| Khách báo "Bạn thử quá nhiều lần" (429 `TOO_MANY_REQUESTS`) | [Rate limit](#rate-limit) |
| Đầy đĩa | `docker image prune -a --filter until=168h` (xóa image không dùng, cũ hơn 7 ngày) |

### Sự kiện giao không được

Việc sau khi đơn commit (dọn giỏ, xác nhận, số bán) đi qua hai chặng: outbox trong PostgreSQL, rồi RabbitMQ ([ADR-0014](../adr/0014-transactional-outbox.md), [ADR-0015](../adr/0015-rabbitmq-after-outbox.md)). Đơn, tiền, kho không bị ảnh hưởng. Xem nó kẹt ở chặng nào:

```bash
# chặng 1: chưa gửi lên RabbitMQ. Bình thường waiting là 0 hoặc vài dòng mới vài giây
dc exec -T postgres psql -U app -d strideshop -c "SELECT count(*) FILTER (WHERE failed_at IS NULL) AS waiting, count(failed_at) AS gave_up, min(created_at) AS oldest FROM common.outbox_event WHERE published_at IS NULL"
# chặng 2: đã gửi, bên nhận làm không được. Queue .failed bình thường là 0
dc exec -T rabbitmq rabbitmqctl -q list_queues name messages consumers
```

| Thấy gì | Nghĩa là | Làm gì |
|---|---|---|
| `waiting` tăng mãi, log có `outbox.broker.down` | RabbitMQ tắt hoặc sai mật khẩu | `dc ps rabbitmq`, `dc logs --tail 50 rabbitmq`. Bật lại là sự kiện tự đi hết, không phải làm gì thêm |
| `gave_up` khác 0 | Không queue nào nhận loại sự kiện đó | Chạy câu *Gửi lại từ outbox* bên dưới sau khi queue đã có lại |
| Queue `events.….failed` khác 0 | Bên nhận hỏng 5 lần | Log `event.delivery.gave-up` có `id` và lỗi. Sửa xong thì *Chuyển về queue cũ* |
| `consumers` là 0 | Backend không nối được tới RabbitMQ | `dc logs backend`, tìm `ListenerContainer` |

**Chuyển về queue cũ**, ví dụ `sales-count`. Chỉ chạy lại tin chưa quá 30 ngày: dấu chống lặp chỉ giữ chừng đó (REV-07, A-5). Lệnh chuyển hết tin đang có rồi tự dừng; mỗi tin lại được thử đủ 5 lần:

```bash
c=sales-count
dc exec -T rabbitmq rabbitmqctl -q set_parameter shovel rerun "{\"src-protocol\":\"amqp091\",\"src-uri\":\"amqp:///%2f\",\"src-queue\":\"events.$c.failed\",\"src-predeclared\":true,\"src-delete-after\":\"queue-length\",\"dest-protocol\":\"amqp091\",\"dest-uri\":\"amqp:///%2f\",\"dest-queue\":\"events.$c\",\"dest-predeclared\":true}"
```

**Bỏ hẳn** tin không cứu được: `dc exec -T rabbitmq rabbitmqctl purge_queue events.sales-count.failed`.

**Gửi lại từ outbox**, khi RabbitMQ mất dữ liệu hoặc sự kiện đã bỏ cuộc. Outbox giữ 7 ngày; bên đã làm xong tự bỏ qua:

```sql
UPDATE common.outbox_event SET published_at = NULL, failed_at = NULL, attempts = 0, next_attempt_at = now()
WHERE created_at > now() - interval '1 day';
```

### Rate limit

nginx giới hạn theo IP khách (REV-08, `nginx/templates/staging.conf.template`; IP lấy từ `CF-Connecting-IP` như §1):

| Đường | Giới hạn | Vì sao |
|---|---|---|
| `POST /api/v1/checkout/orders` | 1 mỗi phút, dồn được 3 | Mỗi đơn thẻ giữ hàng 15 phút: đặt liên tục là giữ hết một size |
| `/api/v1/auth/login`, `register`, `password/forgot`, `password/reset` | 10 mỗi phút, dồn được 5 | Dò mật khẩu, dò email |

Vượt thì 429 dạng `application/problem+json`, `code` `TOO_MANY_REQUESTS`, `Retry-After: 60`; web hiện "Bạn thử quá nhiều lần. Vui lòng chờ một phút rồi thử lại." Xem có bị chặn nhiều không: `dc logs nginx | grep -c 'limiting requests'`. Đổi giới hạn thì sửa `rate=`/`burst=` trong template, rồi `dc up -d --force-recreate nginx` (§4). Nhiều khách dùng chung một IP (mạng công ty) có thể chạm giới hạn đặt đơn; khi đó nâng `burst` trước khi nâng `rate`.

## INF-12 · Giữ image GHCR

Chạy trên máy staging trong /opt/strideshop. Chép scripts/retention.py cùng bộ script triển khai. Dùng biến GHCR_RETENTION_TOKEN từ kho bí mật của máy chủ, không dùng token deploy ngắn hạn. Kiểm kê chỉ cần quyền đọc package. Xóa cần quyền quản trị package và delete:packages. Không lưu token vào Git, log hoặc đối số dòng lệnh.

1. Chạy `python3 -B scripts/test_retention.py`, sau đó `python3 scripts/retention.py`. Đọc danh sách ứng viên trước khi dọn.
2. Mỗi package giữ 10 phiên bản mới nhất, digest thật đang chạy, images.env và images.previous.env. Không xóa image không tag, tag ngoài dạng sha-<40 hex>, hoặc commit có tag Git. Script lấy khóa triển khai, dừng khi không kiểm chứng được bản đang chạy và bản trước.
3. Khi đã duyệt quyền, chạy `python3 scripts/retention.py --apply`. Kiểm tra lại danh sách và smoke test sau khi chạy. Lịch trong crontab của deploy, file biến môi trường riêng do deploy sở hữu, quyền 0600. Đang bật từ 20/12/2026, có `--apply`, kết quả ghi vào `~/ghcr-retention.log`. Bỏ `--apply` để chỉ kiểm kê, xóa dòng cron để tắt.

```cron
15 3 * * 0 cd /opt/strideshop && set -a && . "$HOME/.ghcr-retention.env" && set +a && python3 scripts/retention.py --apply >> "$HOME/ghcr-retention.log" 2>&1
```
