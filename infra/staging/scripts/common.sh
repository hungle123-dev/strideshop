# shellcheck shell=bash
# Nạp bằng `source`, không chạy trực tiếp.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

dc() { docker compose --env-file .env --env-file images.env "$@"; }

# rclone chạy trong container; "$BACKUP_BUCKET" trong lệnh do container điền, script không đọc secret.
# </dev/null: cron và vòng lặp không có stdin cho nó.
rclone_sh() { dc run --rm -T rclone "$1" </dev/null; }
