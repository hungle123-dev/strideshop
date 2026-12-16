#!/usr/bin/env bash
# Tải một bản backup từ object storage rồi khôi phục vào DB RIÊNG tên strideshop_restored. Không đụng tới
# DB đang chạy, nên diễn tập lúc nào cũng được. Đổi sang dùng bản đã khôi phục: docs/runbooks/staging.md.
#
#   bash scripts/restore.sh                  bản mới nhất
#   bash scripts/restore.sh <tên>.dump       một bản cụ thể
source "$(dirname "$0")/common.sh"

umask 077
mkdir -p backups
name=${1:-$(rclone_sh "rclone lsf --include 'strideshop-*.dump' \"backup:\$BACKUP_BUCKET/db\"" | sort | tail -n 1)}
# tên file đi vào câu lệnh shell trong container: chỉ nhận đúng dạng backup.sh đặt
[[ $name =~ ^strideshop-[0-9TZ]+\.dump$ ]] || { echo "no such backup: '$name'" >&2; exit 1; }

started=$SECONDS
# luôn tải lại từ kho: cái cần chứng minh là bản ở xa dùng được, không phải bản còn trên máy
rclone_sh "rclone copyto --ignore-times \"backup:\$BACKUP_BUCKET/db/$name\" /backups/restore.dump"
trap 'rm -f backups/restore.dump' EXIT

dc exec -T postgres dropdb -U app --if-exists strideshop_restored </dev/null
dc exec -T postgres createdb -U app strideshop_restored </dev/null
dc exec -T postgres pg_restore -U app -d strideshop_restored --exit-on-error <backups/restore.dump

counts="SELECT (SELECT max(version::int) FROM public.flyway_schema_history) AS migration,
               (SELECT count(*) FROM catalog.product) AS products,
               (SELECT count(*) FROM identity.account) AS accounts,
               (SELECT count(*) FROM ordering.orders) AS orders"
for db in strideshop strideshop_restored; do
  echo "== $db"
  dc exec -T postgres psql -U app -d "$db" -c "$counts" </dev/null
done
echo "restored $name into strideshop_restored in $((SECONDS - started)) s"
