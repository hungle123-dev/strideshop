#!/usr/bin/env bash
# Backup DB: dump → kiểm đọc được → đẩy lên object storage → xóa bản cũ. cron gọi mỗi đêm
# (docs/runbooks/staging.md). Bước nào hỏng thì dừng với mã lỗi và không xóa bản cũ nào.
source "$(dirname "$0")/common.sh"

KEEP_REMOTE=14d
KEEP_LOCAL_DAYS=3

umask 077
mkdir -p backups
name="strideshop-$(date -u +%Y%m%dT%H%M%SZ).dump"
part="backups/$name.part"
trap 'rm -f "$part"' EXIT

# -Fc: nén sẵn, pg_restore đọc được. Ghi ra .part rồi mới đổi tên: file .dump luôn là file đủ.
dc exec -T postgres pg_dump -U app -d strideshop -Fc </dev/null >"$part"
dc exec -T postgres pg_restore --list <"$part" >/dev/null
mv "$part" "backups/$name"

# rclone so checksum sau khi đẩy, lệch thì báo lỗi
rclone_sh "rclone copyto /backups/$name \"backup:\$BACKUP_BUCKET/db/$name\""
rclone_sh "rclone delete --min-age $KEEP_REMOTE --include 'strideshop-*.dump' \"backup:\$BACKUP_BUCKET/db\""
find backups -name 'strideshop-*.dump' -mtime +"$KEEP_LOCAL_DAYS" -delete

echo "$(date -u +%FT%TZ) backup ok $name $(wc -c <"backups/$name") bytes"
