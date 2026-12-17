# Dựng staging trên Azure và Cloudflare, có giải thích

Ghi lại cách đã dựng `https://stride.hungalo.cv` ngày 2026-12-16, kèm lý do của từng bước. Đọc để hiểu hoặc để làm lại từ đầu. Vận hành hằng ngày (deploy, rollback, backup, khôi phục) xem [runbook staging](staging.md).

IP máy chủ không ghi ở đây, vì cả bài này cố giấu nó. Chỗ nào có `<IP>` thì thay bằng Public IP ở trang Overview của máy trên Azure.

## 1. Bức tranh chung

```
Khách ──https──► Cloudflare ──https──► máy Azure
                 (giấu IP,             │
                  chống DDoS)          └─ nginx ─┬─ /api/v1/* ──► backend ──► postgres
                                                 ├─ /mail ──────► mailpit
                                                 └─ còn lại ────► frontend

Bạn ──ssh (cổng 22, chỉ từ IP nhà)──► máy Azure
```

| Thành phần | Vai trò |
|---|---|
| Ola.cv | Nơi mua và gia hạn tên miền `hungalo.cv` |
| Cloudflare | Trả lời "tên miền này ở đâu", đứng chắn trước máy chủ |
| Azure | Cho thuê máy chủ (VPS) |
| Docker | Chạy các phần của cửa hàng, mỗi phần một container |
| GHCR | Kho trên GitHub chứa image (cửa hàng đã đóng gói) do CI tạo ra |
| nginx | Cửa vào duy nhất trong máy chủ: nhận request, chuyển đúng chỗ |
| certbot | Lấy và tự gia hạn chứng chỉ HTTPS |

Thứ tự làm: máy chủ → SSH → Docker → tên miền → cấu hình → chứng chỉ → bật cửa hàng → chặn đường vào thẳng.

Nhìn đầu dòng lệnh để biết đang ở đâu:

| Đầu dòng | Đang ở |
|---|---|
| `PS D:\…>` | Laptop (PowerShell) |
| `azureuser@strideshop-staging:~$` | Máy chủ, user quản trị |
| `root@strideshop-staging:~#` | Máy chủ, toàn quyền |
| `deploy@strideshop-staging:~$` | Máy chủ, user chạy cửa hàng |

## 2. Tạo máy chủ trên Azure

Portal → **Create a resource** → **Virtual machine**.

| Mục | Chọn | Vì sao |
|---|---|---|
| Subscription | Azure for Students | Trừ vào $100 tín dụng |
| Resource group | `rg-strideshop-staging` | Gom mọi thứ một chỗ. Xóa group là xóa sạch, không sót ổ đĩa hay IP còn tính tiền |
| Region | Southeast Asia | Singapore, gần Việt Nam |
| Image | Ubuntu Server 24.04 LTS, **x64** | CI chỉ build image cho x64, không chạy được trên Arm |
| Size | `B2als_v2` (2 vCPU, 4 GB) | Đo lúc tải nặng hết khoảng 1,4 GB, cộng hệ điều hành và dự phòng là khoảng 2,5 GB |
| Authentication | SSH public key | An toàn hơn mật khẩu (mục 3) |
| Inbound ports | 22, 80, 443 | Xem bảng cổng bên dưới |
| OS disk | Premium SSD, 64 GiB | "Image default" chỉ khoảng 30 GB |
| Backup, Auto-shutdown | Tắt | Không cần, và Backup tốn thêm tiền |

Cổng là các "cửa" của máy chủ:

| Cổng | Dùng để | Cuối cùng mở cho ai |
|---|---|---|
| 22 | SSH: điều khiển máy chủ | Chỉ IP nhà bạn |
| 80 | `http://`: chuyển khách sang HTTPS, và để Let's Encrypt xác minh tên miền | Chỉ Cloudflare |
| 443 | `https://`: cửa hàng | Chỉ Cloudflare |

Sau khi tạo: **Network settings** → rule **SSH** → Source **My IP address**. Azure chỉ ghi IP tại lúc lưu. Mạng nhà đổi IP thì SSH báo `Connection timed out`, phải vào chọn lại.

Nên đặt cảnh báo ở **Cost Management → Budgets**. Nó chỉ gửi email, không tự tắt máy.

## 3. SSH: vào máy chủ

SSH là đường điều khiển máy chủ từ xa, có mã hóa. Đăng nhập bằng một cặp key:

- **Public key** (`.pub`): như ổ khóa, đặt trên máy chủ, ai thấy cũng được.
- **Private key** (không đuôi): như chìa khóa, **chỉ ở laptop, không gửi cho ai**.

Tạo cặp key riêng cho máy này (laptop):

```powershell
ssh-keygen -t ed25519 -f $env:USERPROFILE\.ssh\strideshop
Get-Content $env:USERPROFILE\.ssh\strideshop.pub | Set-Clipboard
```

Dán public key vào ô SSH public key lúc tạo máy. Máy đã tạo rồi thì vào **Help → Reset password → Add SSH public key**, username `azureuser`.

**Passphrase** là mật khẩu của file key, khác mật khẩu Azure hay Windows. Quên thì không lấy lại được, phải tạo key mới.

Đặt tên tắt trong `C:\Users\<tên>\.ssh\config` để khỏi gõ IP và đường dẫn key:

```
Host azure
  HostName <IP>
  User azureuser
  IdentityFile ~/.ssh/strideshop
  IdentitiesOnly yes

Host stride
  HostName <IP>
  User deploy
  IdentityFile ~/.ssh/strideshop
  IdentitiesOnly yes
```

| Lệnh | Dùng khi |
|---|---|
| `ssh azure` | Cài đặt hệ thống (gõ thêm `sudo -i` để có toàn quyền) |
| `ssh stride` | Chạy, deploy cửa hàng. Dùng hằng ngày |
| `exit` | Thoát. Cửa hàng vẫn chạy |

## 4. Chuẩn bị máy chủ

Vào bằng `ssh azure`, rồi `sudo -i`.

```bash
apt update && apt -y upgrade               # cập nhật bản vá bảo mật
curl -fsSL https://get.docker.com | sh     # cài Docker bằng script chính thức
```

Tạo user `deploy`. Không dùng `root` hằng ngày, vì gõ nhầm một lệnh là có thể hỏng cả máy:

```bash
adduser --disabled-password --gecos "" deploy     # không có mật khẩu: chỉ vào được bằng key
usermod -aG docker deploy                         # cho phép dùng Docker
install -d -m 700 -o deploy -g deploy /home/deploy/.ssh
install -m 600 -o deploy -g deploy /home/azureuser/.ssh/authorized_keys /home/deploy/.ssh/authorized_keys
install -d -m 750 -o deploy -g deploy /opt/strideshop
```

Trên Azure phải chép key từ `azureuser`, **không** chép từ `root` như runbook: file key của `root` thường có lệnh chặn đăng nhập, chép sang thì `deploy` không vào được.

Bật tường lửa trong máy. Cho phép SSH **trước** khi bật, nếu không sẽ tự khóa mình ở ngoài:

```bash
ufw allow OpenSSH && ufw allow 80/tcp && ufw allow 443/tcp && ufw --force enable
```

Cấm đăng nhập bằng mật khẩu và bằng `root`. Chỉ làm khi `ssh stride` đã vào được, và giữ cửa sổ cũ tới khi thử lại xong:

```bash
printf 'PasswordAuthentication no\nPermitRootLogin no\n' > /etc/ssh/sshd_config.d/00-strideshop.conf
sshd -t && systemctl reload ssh                              # -t: kiểm tra file trước khi áp dụng
sshd -T | grep -E "passwordauthentication|permitrootlogin"   # cả hai phải là no
```

## 5. Tên miền và Cloudflare

**DNS** là danh bạ của internet: đổi tên miền thành địa chỉ IP. **Nameserver** là nơi giữ danh bạ của một tên miền. Ban đầu Ola.cv giữ, ta chuyển cho Cloudflare.

1. Cloudflare → **Add a domain** → `hungalo.cv` → gói **Free**.
2. Xóa các bản ghi tự quét được nếu chúng hỏng. Tên `www` vẫn là của mình, sau này thêm lại lúc nào cũng được.
3. **Add record**: Type `A`, Name `stride`, IPv4 `<IP>`, **Proxied** (mây cam).
4. **Continue to activation**, copy 2 nameserver của Cloudflare.
5. Ola.cv → `hungalo.cv` → **Change Nameservers**: điền 2 địa chỉ trên **một dòng, cách nhau bằng dấu phẩy**.
6. Chờ. Lần này mất chưa tới một giờ, có thể tới 24 giờ.

Từ đó sửa DNS ở Cloudflare, còn gia hạn tên miền vẫn ở Ola.cv.

### Proxied hay DNS only

| | DNS only (mây xám) | Proxied (mây cam), đang dùng |
|---|---|---|
| Khách đi đường nào | Thẳng vào máy chủ | Qua Cloudflare |
| IP máy chủ | Ai tra cũng thấy | Được giấu |
| Chống DDoS, cache | Không | Có |
| Cần cấu hình thêm | Không | nginx đọc IP khách từ `CF-Connecting-IP` |

Dòng cuối: khi Cloudflare đứng giữa, máy chủ thấy ai cũng đến từ IP của Cloudflare. Cloudflare ghi IP thật của khách vào header `CF-Connecting-IP`. File [`cloudflare.conf.template`](../../infra/staging/nginx/templates/cloudflare.conf.template) bảo nginx đọc header đó, nhưng **chỉ tin khi kết nối đến từ IP của Cloudflare**, vì ai cũng tự ghi header giả được.

### SSL/TLS

- **Overview → Full (strict)**: mã hóa cả đoạn Cloudflare → máy chủ và kiểm tra chứng chỉ. *Flexible* gây vòng lặp chuyển hướng.
- **Edge Certificates → Always Use HTTPS: tắt**: nginx tự chuyển hướng, và Let's Encrypt cần vào được cổng 80.

## 6. Đưa cấu hình lên máy chủ

Máy chủ không cần code Java hay giao diện, chỉ cần thư mục `infra/staging/`. Trên laptop, ở gốc dự án:

```powershell
git -c core.autocrlf=false archive --format=tar -o $env:TEMP\staging.tar HEAD:infra/staging
scp $env:TEMP\staging.tar stride:/tmp/
ssh stride "tar -xf /tmp/staging.tar -C /opt/strideshop && rm /tmp/staging.tar"
```

Lần lượt: đóng gói → gửi qua SSH → giải nén. `git archive HEAD` chỉ lấy những gì **đã commit**.

`core.autocrlf=false` là bắt buộc trên Windows. Thiếu nó, Git đổi xuống dòng sang kiểu Windows, mỗi dòng dính một ký tự ẩn (`\r`), làm hỏng script và `.env` trên Linux. Kiểm tra trên máy chủ: `grep -rl $'\r' /opt/strideshop || echo sach`.

Các bước còn lại ở trên máy chủ (`ssh stride`), trong `/opt/strideshop`.

### `.env`: cài đặt bí mật của riêng máy này

```bash
cd /opt/strideshop
cp .env.example .env && chmod 600 .env      # 600: chỉ deploy đọc được
sed -i "s|^DOMAIN=.*|DOMAIN=stride.hungalo.cv|" .env
sed -i "s|^DB_PASSWORD=.*|DB_PASSWORD=$(openssl rand -hex 24)|" .env
sed -i "s|^JWT_PRIVATE_KEY=.*|JWT_PRIVATE_KEY=$(openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 2>/dev/null | grep -v -- '-----' | tr -d '\n')|" .env
sed -i "s|^BOOTSTRAP_STAFF_PASSWORD=.*|BOOTSTRAP_STAFF_PASSWORD=$(openssl rand -hex 12)|" .env
nano .env                                   # điền CERTBOT_EMAIL và BOOTSTRAP_STAFF_EMAIL
```

| Biến | Dùng để |
|---|---|
| `DOMAIN` | Tên miền cho nginx, chứng chỉ, link trong email |
| `CERTBOT_EMAIL` | Đăng ký với Let's Encrypt |
| `DB_PASSWORD` | Mật khẩu PostgreSQL |
| `JWT_PRIVATE_KEY` | Ký phiên đăng nhập của khách |
| `BOOTSTRAP_STAFF_*` | Tài khoản quản trị đầu tiên |
| `BACKUP_S3_*` | Kho R2 chứa backup và key của riêng bucket đó ([runbook §6](staging.md)) |
| `STRIPE_*` | Key và webhook của Stripe chế độ thử ([runbook §1](staging.md)) |
| `IMAGE_*` | Kho R2 chứa ảnh sản phẩm, key riêng, và địa chỉ công khai của bucket ([runbook §1](staging.md)) |

- **Không chạy lại** các lệnh sinh mật khẩu sau khi cửa hàng đã chạy: mật khẩu trong file sẽ không còn khớp với database.
- Giữ một bản `.env` trong trình quản lý mật khẩu. Không commit, không gửi cho ai.
- `.env` chỉ có ở máy chủ. `docker-compose.yml` chia từng giá trị cho đúng container, nên `backend/` và `frontend/` không cần `.env` riêng ở đây.

### `images.env`: đang chạy phiên bản nào

```
BACKEND_IMAGE=ghcr.io/hungle123-dev/strideshop-backend@sha256:…
FRONTEND_IMAGE=ghcr.io/hungle123-dev/strideshop-frontend@sha256:…
```

`sha256:…` (digest) như dấu vân tay, chỉ đúng một bản duy nhất. Lấy ở phần Summary của run `backend`, `frontend` gần nhất trên `main`. **Deploy và rollback chỉ là sửa file này.**

### Đăng nhập GHCR và mật khẩu vào trang

```bash
docker login ghcr.io -u hungle123-dev     # mật khẩu là token GitHub (classic) chỉ có quyền read:packages
printf 'demo:%s\n' "$(openssl passwd -apr1)" > nginx/htpasswd
```

Dòng hai tạo tài khoản `demo` để vào trang web (basic auth). Cần nó vì cửa hàng chưa khóa đăng nhập sai và chưa giới hạn request (M7), và vì `/mail` hiện mọi email, kể cả link đặt lại mật khẩu. API không nằm sau lớp này.

Token GHCR có hạn. Hết hạn thì `dc pull` báo lỗi, tạo token mới rồi `docker login` lại.

## 7. Bật cửa hàng

```bash
echo "alias dc='docker compose --env-file .env --env-file images.env'" >> ~/.bashrc && source ~/.bashrc

dc pull postgres backend frontend mailpit
dc up -d --wait postgres backend frontend mailpit    # -d: chạy nền; --wait: chờ tới khi healthy
```

nginx chưa bật được vì nó cần chứng chỉ. **Chứng chỉ HTTPS** chứng minh máy này đúng là `stride.hungalo.cv`. Let's Encrypt cấp miễn phí, sau khi gọi vào cổng 80 để kiểm tra:

```bash
bash scripts/init-cert.sh --dry-run    # chạy thử, vì số lần lấy thật có giới hạn
bash scripts/init-cert.sh              # lấy thật, chỉ một lần; certbot tự gia hạn về sau
dc up -d --wait                        # bật nốt nginx và certbot
dc ps                                  # đủ 6 dòng
```

## 8. Chặn đường vào thẳng máy chủ

Bật Proxied mới chỉ giấu IP. Ai đã biết IP vẫn vào thẳng được, bỏ qua Cloudflare. Azure → **Network settings**, rule **HTTP** và **HTTPS**: Source **IP Addresses**, dán [dải IPv4 của Cloudflare](https://www.cloudflare.com/ips-v4), cách nhau bằng dấu phẩy.

`ufw` không làm thay được việc này, vì cổng do Docker mở đi vòng qua nó.

Kết quả kiểm ngày 2026-12-16:

| Kiểm tra | Kết quả |
|---|---|
| Vào thẳng IP, cổng 80 và 443 | Bị chặn |
| Trang web, `/mail` khi chưa có mật khẩu | 401 |
| `http://` | Chuyển sang `https://` |
| API sản phẩm | 200 |
| SSH | Chỉ nhận key |

## 9. Lỗi đã gặp

| Thấy | Nguyên nhân | Cách sửa |
|---|---|---|
| `ssh … Connection timed out` | Mạng nhà đổi IP, hoặc gõ nhầm IP nhà thay cho IP máy chủ | Rule SSH → chọn lại **My IP address**; kiểm tra IP trong lệnh |
| `Permission denied (publickey)` | Sai passphrase hoặc sai key | Tạo key mới, thêm qua **Reset password** trên Azure |
| `apt … Permission denied` | Chưa có quyền quản trị | `sudo -i` trước |
| Ola.cv: `not a valid domain` | Hai nameserver viết hai dòng | Viết một dòng, cách nhau bằng dấu phẩy |
| Giá trị trong `.env` dài dư 1 ký tự | Xuống dòng kiểu Windows | `sed -i 's/\r$//' .env`, gửi lại file với `core.autocrlf=false` |
| Laptop báo không tìm thấy `stride.hungalo.cv` | Máy hoặc Wi-Fi nhớ kết quả DNS cũ | `ipconfig /flushdns`, hoặc chờ |

## 10. Lệnh hay dùng

Trên máy chủ, trong `/opt/strideshop`:

| Lệnh | Làm gì |
|---|---|
| `dc ps` | Xem phần nào đang chạy |
| `dc logs -f --tail 100 backend` | Xem nhật ký backend, Ctrl+C để thoát |
| `dc restart backend` | Khởi động lại một phần |
| `docker stats` | RAM, CPU từng phần |
| `free -h`, `df -h /` | RAM, ổ đĩa của máy |

**Không chạy `dc down -v`**: `-v` xóa luôn database và chứng chỉ.

## 11. Việc còn lại và ngày cần nhớ

- [x] Backup database lên R2 mỗi đêm ([runbook §6](staging.md)): bật ngày 2026-12-17, đã thử khôi phục
- [x] Kiểm tra còn sống từ bên ngoài bằng UptimeRobot ([runbook §7.1](staging.md)): bật và thử báo động ngày 2026-12-17
- [x] Cảnh báo khi backup không chạy, bằng healthchecks.io ([runbook §7.2](staging.md)): `backup.sh` gọi được check ngày 2026-12-17
- [x] Stripe chế độ thử, thay cho thanh toán giả: bật ngày 2026-12-17
- [x] Tự deploy và rollback bằng job `deploy-staging` ([runbook §5](staging.md)): chạy từ 2026-12-17, cổng 22 chỉ mở cho IP của runner trong lúc job chạy
- [x] Kho ảnh sản phẩm trên R2: bật ngày 2026-12-17

| Ngày | Việc |
|---|---|
| Khoảng 2027-01-20 | Thử gia hạn Azure for Students |
| Trước 2027-02-04 | Tín dụng Azure hết hạn. Phải backup xong, và có chỗ mới nếu không gia hạn được |
| Trước 2027-12-16 | Gia hạn `hungalo.cv` ở Ola.cv (tự động gia hạn đang tắt) |
