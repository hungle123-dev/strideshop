#!/usr/bin/env bash
# Lấy chứng chỉ lần đầu. Chạy một lần, trước khi bật nginx: nginx không khởi động được khi chưa có file
# chứng chỉ. Cần DNS của DOMAIN đã trỏ về máy này và cổng 80 đang trống. Về sau service certbot tự gia hạn.
#
#   bash scripts/init-cert.sh --dry-run   thử, không lưu gì (Let's Encrypt giới hạn số lần lấy thật)
#   bash scripts/init-cert.sh
source "$(dirname "$0")/common.sh"

domain=$(sed -n 's/^DOMAIN=//p' .env)
email=$(sed -n 's/^CERTBOT_EMAIL=//p' .env)
: "${domain:?DOMAIN is empty in .env}" "${email:?CERTBOT_EMAIL is empty in .env}"

dc run --rm -p 80:80 --entrypoint certbot certbot certonly \
  --standalone --non-interactive --agree-tos \
  --email "$email" --domain "$domain" --cert-name strideshop "$@"
