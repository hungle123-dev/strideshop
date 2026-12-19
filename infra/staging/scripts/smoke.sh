#!/usr/bin/env bash
# Kiểm staging từ ngoài vào, qua internet, như một người dùng thật. Chạy sau mỗi lần deploy, từ máy nào
# cũng được (không cần Docker). Không ghi gì vào DB.
#
#   BASE_URL=https://staging.example.com BASIC_AUTH=user:password bash infra/staging/scripts/smoke.sh
set -euo pipefail
: "${BASE_URL:?}" "${BASIC_AUTH:?}"
BASE_URL=${BASE_URL%/}
failed=0

# Đáp ứng đầy đủ (dòng trạng thái, header) của một request. Mật khẩu đi qua stdin, không lên dòng lệnh.
request() {
  local auth=$1; shift
  local config=""
  [ "$auth" = basic ] && config="user = \"$BASIC_AUTH\""
  printf '%s\n' "$config" | curl -sS -K - -o /dev/null -D - --max-time 15 "$@" 2>&1 | tr -d '\r' || true
}

check() {
  local name=$1 want=$2 got=$3
  if grep -qiE -- "$want" <<<"$got"; then
    echo "ok    $name"
  else
    echo "FAIL  $name: want /$want/, got: $(head -n 1 <<<"$got")"
    failed=1
  fi
}

# Container vừa thay: chờ khoảng 60 giây cho web và API trả lời rồi mới chấm
while [ "$SECONDS" -lt 60 ]; do
  api=$(request none "$BASE_URL/api/v1/products?size=1")
  web=$(request basic "$BASE_URL/")
  if [[ $api =~ ^HTTP/[0-9.]+\ 200 && $web =~ ^HTTP/[0-9.]+\ 200 ]]; then break; fi
  sleep 3
done

# Kèm basic auth: trang web đã mở (2026-12-19), nginx bỏ qua header này; vẫn đúng khi máy chủ còn
# config cũ, nên deploy không bị rollback chỉ vì nginx chưa được nạp lại
home=$(request basic "$BASE_URL/")
check "home page"                     '^HTTP/[0-9.]+ 200' "$home"
check "HSTS header"                   '^strict-transport-security:' "$home"
check "mail needs basic auth"         '^HTTP/[0-9.]+ 401' "$(request none "$BASE_URL/mail/")"
check "mail, signed in"               '^HTTP/[0-9.]+ 200' "$(request basic "$BASE_URL/mail/")"
check "http goes to https"            '^location: https://' "$(request none "http://${BASE_URL#https://}/")"
check "products API, no basic auth"   '^HTTP/[0-9.]+ 200' "$(request none "$BASE_URL/api/v1/products?size=1")"
check "API ignores basic auth"        '^HTTP/[0-9.]+ 200' "$(request basic "$BASE_URL/api/v1/products?size=1")"
check "actuator is not public"        '^HTTP/[0-9.]+ 404' "$(request basic "$BASE_URL/actuator/health")"
check "metrics are not public"        '^HTTP/[0-9.]+ 404' "$(request basic "$BASE_URL/actuator/prometheus")"
check "readiness needs basic auth"    '^HTTP/[0-9.]+ 401' "$(request none "$BASE_URL/actuator/health/readiness")"
check "readiness, signed in"          '^HTTP/[0-9.]+ 200' "$(request basic "$BASE_URL/actuator/health/readiness")"
# đăng xuất khi chưa đăng nhập: không đổi gì, nhưng trả về đúng cookie phiên
check "session cookie is Secure"      '^set-cookie: refresh_token=.*; *secure' \
  "$(request none -X POST -H "Origin: $BASE_URL" "$BASE_URL/api/v1/auth/logout")"
# chữ ký sai: backend trả 400. 401 nghĩa là basic auth đã chặn Stripe.
check "webhook reaches the backend"   '^HTTP/[0-9.]+ 400' \
  "$(request none -X POST -H 'Content-Type: application/json' -H 'Stripe-Signature: t=1,v1=0' -d '{}' \
    "$BASE_URL/api/v1/webhooks/stripe")"

exit "$failed"
