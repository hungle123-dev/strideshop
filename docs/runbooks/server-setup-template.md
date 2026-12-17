# Mẫu: đưa một dự án Docker lên server mới

Dùng cho server, tên miền, dự án bất kỳ. Điền bảng ở mục 0 rồi làm từ trên xuống. Muốn hiểu *vì sao* ở từng bước, đọc [bài đã làm với Azure và Cloudflare](azure-cloudflare-guide.md). Riêng StrideShop dùng [runbook staging](staging.md), vì nó có sẵn cấu hình và script.

Cần có trước: server Ubuntu 24.04 có IPv4, một tên miền, dự án đã đóng gói thành Docker image.

## 0. Điền trước khi làm

| Tên | Ý nghĩa | Ví dụ | Của bạn |
|---|---|---|---|
| `IP` | IP công khai của server | `203.0.113.10` | |
| `ADMIN` | User nhà cung cấp tạo sẵn | Azure: `azureuser` (tự đặt), nhiều nơi khác: `ubuntu` hoặc `root` | |
| `APP` | Tên ngắn của dự án, chữ thường, không dấu | `myshop` | |
| `DOMAIN` | Địa chỉ đầy đủ của trang | `shop.example.com` | |
| `EMAIL` | Email đăng ký chứng chỉ | | |
| `APP_PORT` | Cổng ứng dụng nghe bên trong container | `3000`, `8080` | |
| `IMAGE` | Image của ứng dụng, nên ghi theo digest | `ghcr.io/ten/app@sha256:…` | |

Ngày cần nhớ: server hết hạn ____ · tên miền hết hạn ____ · token kho image hết hạn ____

## 1. Chọn server

- [ ] **RAM**: đo `docker stats` lúc có tải, lấy (tổng mức cao nhất + 0,5 GB) × 1,3
- [ ] **CPU đúng loại với image**: thường là x64. Image chỉ build cho x64 thì không chạy được trên Arm
- [ ] **Vị trí** gần người dùng (Việt Nam: Singapore)
- [ ] **Đăng nhập bằng SSH key**, không dùng mật khẩu
- [ ] **Giá**: đã tính ổ đĩa, IPv4, thuế, và giá khi gia hạn

## 2. SSH key và tên tắt (laptop, PowerShell)

Sửa 3 dòng đầu rồi chạy. Mỗi server một key, lỡ lộ thì chỉ phải thay một cái:

```powershell
$IP = "203.0.113.10"
$ADMIN = "azureuser"
$APP = "myshop"

ssh-keygen -t ed25519 -f "$env:USERPROFILE\.ssh\$APP"
Get-Content "$env:USERPROFILE\.ssh\$APP.pub" | Set-Clipboard
```

Dán public key vào nhà cung cấp lúc tạo server. Sau đó thêm tên tắt, **trong cùng cửa sổ** (mở cửa sổ mới thì chạy lại 3 dòng đầu):

```powershell
Add-Content -Encoding ascii "$env:USERPROFILE\.ssh\config" @"

Host $APP-admin
  HostName $IP
  User $ADMIN
  IdentityFile ~/.ssh/$APP
  IdentitiesOnly yes

Host $APP
  HostName $IP
  User deploy
  IdentityFile ~/.ssh/$APP
  IdentitiesOnly yes
"@
```

- [ ] `ssh myshop-admin` vào được (thay `myshop` bằng tên của bạn)

## 3. Chuẩn bị server

Vào bằng `ssh myshop-admin`, rồi `sudo -i`. Sửa 2 dòng đầu:

```bash
APP=myshop
ADMIN=azureuser

apt update && apt -y upgrade
curl -fsSL https://get.docker.com | sh

adduser --disabled-password --gecos "" deploy
usermod -aG docker deploy
install -d -m 700 -o deploy -g deploy /home/deploy/.ssh
install -m 600 -o deploy -g deploy "$(getent passwd "$ADMIN" | cut -d: -f6)/.ssh/authorized_keys" /home/deploy/.ssh/authorized_keys
install -d -m 750 -o deploy -g deploy "/opt/$APP"

ufw allow OpenSSH && ufw allow 80/tcp && ufw allow 443/tcp && ufw --force enable
```

`ADMIN` phải là user bạn **thật sự đăng nhập**. Trên Azure đừng ghi `root`: file key của nó có lệnh chặn đăng nhập.

- [ ] Mở cửa sổ khác: `ssh myshop` vào được, `docker ps` không báo lỗi

Đạt rồi mới khóa SSH. Giữ cửa sổ cũ tới khi thử lại xong:

```bash
# ADMIN là azureuser, ubuntu… (có sudo): no
# ADMIN là root: prohibit-password (root vẫn vào được bằng key). Để no thì không còn ai có quyền quản trị
ROOT_LOGIN=no
printf 'PasswordAuthentication no\nPermitRootLogin %s\n' "$ROOT_LOGIN" > /etc/ssh/sshd_config.d/00-hardening.conf
sshd -t && systemctl reload ssh
```

- [ ] Cả hai tên tắt vẫn vào được

## 4. Tường lửa của nhà cung cấp

Azure gọi là *Network security group*, nơi khác là *Firewall* hoặc *Security group*.

| Cổng | Lúc cài đặt | Khi xong (mục 8) |
|---|---|---|
| 22 | Chỉ IP của bạn | Giữ nguyên |
| 80, 443 | Mọi nơi | Proxied: chỉ Cloudflare. DNS only: mọi nơi |
| Còn lại | Chặn | Chặn |

Nhà cung cấp không có tường lửa riêng: bật Proxied vẫn giấu được IP, nhưng ai đã biết IP thì vào thẳng được, vì cổng Docker mở đi vòng qua `ufw`.

## 5. Tên miền và Cloudflare

Tên miền đã ở Cloudflare rồi thì chỉ làm bước 3 và 5.

1. [ ] Cloudflare → **Add a domain** → gói Free
2. [ ] Nơi mua tên miền: tắt **DNSSEC** nếu đang bật, thay nameserver bằng 2 cái Cloudflare đưa
3. [ ] **Add record**: `A`, tên con (ví dụ `shop`), `IP`, chọn **Proxied** ngay từ đầu
4. [ ] Chờ domain **Active**
5. [ ] **SSL/TLS**: Overview → **Full (strict)**; Edge Certificates → **Always Use HTTPS** tắt

Kiểm tra: `Resolve-DnsName shop.example.com -Server 1.1.1.1` trả về IP của Cloudflare, không phải IP server.

Không dùng Cloudflare thì thêm bản ghi `A` ở nơi quản lý DNS, bỏ bước 5, và bỏ file `cloudflare.conf.template` ở mục 6.

## 6. Bộ cấu hình tối thiểu

Đặt trong repo của dự án, ví dụ ở thư mục `deploy/`:

```
deploy/
├── docker-compose.yml
├── .env.example
└── nginx/templates/
    ├── site.conf.template
    └── cloudflare.conf.template   ← chép nguyên từ infra/staging/nginx/templates/ của StrideShop
```

`docker-compose.yml`:

```yaml
x-service: &service
  restart: unless-stopped
  logging:
    driver: json-file
    options: { max-size: "10m", max-file: "5" }

services:
  app:
    <<: *service
    image: ${IMAGE:?set in .env}
    mem_limit: 512m
    # Không có "ports": chỉ nginx được mở ra internet
    # environment:
    #   TEN_BIEN: ${TEN_BIEN:?set in .env}

  nginx:
    <<: *service
    image: nginx:1.28-alpine
    mem_limit: 128m
    depends_on: [app]
    ports: ["80:80", "443:443"]
    environment:
      DOMAIN: ${DOMAIN:?set in .env}
      APP_PORT: ${APP_PORT:?set in .env}
      NGINX_ENVSUBST_FILTER: ^(DOMAIN|APP_PORT)$$
    volumes:
      - ./nginx/templates:/etc/nginx/templates:ro
      - letsencrypt:/etc/letsencrypt:ro
      - acme:/var/www/certbot:ro
    # nạp lại mỗi 6 giờ để dùng chứng chỉ vừa gia hạn
    command:
      - sh
      - -c
      - (while sleep 6h; do nginx -s reload; done) & exec /docker-entrypoint.sh nginx -g 'daemon off;'

  certbot:
    <<: *service
    image: certbot/certbot:v5.12.0
    mem_limit: 256m
    volumes:
      - letsencrypt:/etc/letsencrypt
      - acme:/var/www/certbot
    entrypoint: ["sh", "-c"]
    command:
      - trap exit TERM; while :; do certbot renew --webroot -w /var/www/certbot --quiet; sleep 12h & wait $$!; done

volumes:
  letsencrypt:
  acme:
```

`nginx/templates/site.conf.template`:

```nginx
# resolve: container tạo lại lúc deploy thì đổi IP, nginx tự hỏi lại thay vì trả 502
upstream app {
    zone app 64k;
    resolver 127.0.0.11 valid=5s;
    server app:${APP_PORT} resolve;
}

server_tokens off;

# Gọi bằng IP hay tên miền lạ: đóng kết nối
server {
    listen 80 default_server;
    listen 443 ssl default_server;
    ssl_reject_handshake on;
    return 444;
}

server {
    listen 80;
    server_name ${DOMAIN};

    location /.well-known/acme-challenge/ { root /var/www/certbot; }
    location / { return 301 https://${DOMAIN}$request_uri; }
}

server {
    listen 443 ssl;
    http2 on;
    server_name ${DOMAIN};

    ssl_certificate     /etc/letsencrypt/live/site/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/site/privkey.pem;
    ssl_protocols TLSv1.2 TLSv1.3;

    location / {
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-For $remote_addr;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_pass http://app;
    }
}
```

`.env.example` (commit được, vì không có giá trị thật):

```
DOMAIN=
EMAIL=
APP_PORT=
IMAGE=
```

Cần database, mật khẩu vào trang (basic auth), backup: xem cách làm trong [`infra/staging/`](../../infra/staging/) của StrideShop.

## 7. Đưa lên và bật

**Laptop**, ở gốc dự án, sau khi đã commit thư mục `deploy/`:

```powershell
$APP = "myshop"
git -c core.autocrlf=false archive --format=tar -o "$env:TEMP\$APP.tar" HEAD:deploy
scp "$env:TEMP\$APP.tar" "${APP}:/tmp/"
ssh $APP "tar -xf /tmp/$APP.tar -C /opt/$APP && rm /tmp/$APP.tar"
```

**Server** (`ssh myshop`):

```bash
cd /opt/myshop
cp .env.example .env && chmod 600 .env
nano .env                              # sinh mật khẩu ngẫu nhiên: openssl rand -hex 24
grep -rl $'\r' . || echo sach          # phải in ra "sach"
docker login ghcr.io -u <tài-khoản>    # chỉ khi image để riêng tư; token chỉ có quyền đọc
```

Lấy chứng chỉ. Chạy thử trước, được rồi thì chạy lại **không có** `--dry-run`:

```bash
set -a; . ./.env; set +a
docker compose run --rm -p 80:80 --entrypoint certbot certbot certonly \
  --standalone --non-interactive --agree-tos \
  --email "$EMAIL" --domain "$DOMAIN" --cert-name site --dry-run
```

Bật:

```bash
docker compose pull
docker compose up -d --wait
docker compose ps
```

Deploy bản mới về sau: đổi `IMAGE` trong `.env`, rồi `docker compose pull app && docker compose up -d --wait`. Rollback: đổi lại giá trị cũ và chạy đúng hai lệnh đó.

## 8. Kiểm tra cuối

- [ ] Dùng Proxied: tường lửa của nhà cung cấp, cổng 80 và 443 chỉ nhận từ [IP của Cloudflare](https://www.cloudflare.com/ips-v4)
- [ ] `https://DOMAIN` mở được, `http://DOMAIN` tự chuyển sang `https://`
- [ ] Vào thẳng server bị chặn: `curl.exe -m 10 --resolve "DOMAIN:443:IP" https://DOMAIN` phải hết giờ
- [ ] `sudo sshd -T | grep -E "passwordauthentication|permitrootlogin"` đúng như mục 3
- [ ] `sudo reboot`, chờ một phút, trang tự chạy lại
- [ ] `.env` đã có bản lưu trong trình quản lý mật khẩu
- [ ] Database có backup **ở nơi khác server**, và đã thử khôi phục một lần
- [ ] Cảnh báo chi phí đã đặt, ngày hết hạn ở mục 0 đã ghi vào lịch

## 9. Chuyển sang server khác

1. Làm mục 1 đến 4 với server mới.
2. Server cũ: backup database. Từ lúc này đừng cho ghi thêm dữ liệu.
3. Chép thư mục cấu hình và `.env` cũ sang, khôi phục database.
4. Cloudflare: đổi IP của bản ghi `A`. Đang Proxied thì gần như có hiệu lực ngay.
5. Lấy chứng chỉ, bật ứng dụng, làm lại mục 8. Trang gián đoạn từ bước 2 tới hết bước này.
6. Chạy ổn vài ngày rồi mới xóa server cũ.
