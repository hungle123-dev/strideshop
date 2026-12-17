#!/usr/bin/env bash
# Đổi phiên bản đang chạy (docs/runbooks/staging.md §4, §5). Job deploy-staging gọi qua SSH; gõ tay cũng được.
#
#   bash scripts/deploy.sh deploy backend sha256:…     # hoặc frontend
#   bash scripts/deploy.sh rollback                    # về đúng images.env trước lần deploy gần nhất
#
# Bản mới không lên được thì script tự trả bản cũ rồi thoát với mã lỗi. Bản mới lên được nhưng chạy sai
# thì máy chủ không tự biết: smoke.sh ở bên ngoài phát hiện, rồi job gọi `rollback`.
source "$(dirname "$0")/common.sh"

# Key SSH của job bị khóa vào script này (command="…" trong authorized_keys): sshd bỏ qua lệnh job gửi và
# đặt nó vào SSH_ORIGINAL_COMMAND. Chỉ tách theo dấu cách, không eval, nên không chèn lệnh khác vào được.
if [ $# -eq 0 ]; then
  read -r -a args <<<"${SSH_ORIGINAL_COMMAND:-}"
  set -- "${args[@]}"
fi

die() { echo "deploy: $*" >&2; exit 2; }
up() { dc up -d --wait --wait-timeout 180; }
restore() { cp images.previous.env images.env && up; }

# Hai lần deploy chồng nhau thì lần sau ghi đè images.previous.env của lần trước. Job đã xếp hàng bằng
# concurrency; khóa này giữ cho cả lúc có người gõ tay.
exec 9>.deploy.lock
flock -w 300 9 || die "another deploy is running"

case "${1:-}" in
  rollback)
    [ $# -eq 1 ] || die "usage: rollback"
    restore
    echo "rolled back to:" && cat images.env
    exit 0
    ;;
  deploy) [ $# -eq 3 ] || die "usage: deploy backend|frontend sha256:<digest>" ;;
  *) die "usage: deploy backend|frontend sha256:<digest> | rollback" ;;
esac

service=$2 digest=$3
case "$service" in
  backend) key=BACKEND_IMAGE ;;
  frontend) key=FRONTEND_IMAGE ;;
  *) die "unknown service" ;;
esac
[[ $digest =~ ^sha256:[0-9a-f]{64}$ ]] || die "not a digest"

switched=0
auth=""
on_exit() {
  local code=$?
  trap - EXIT
  [ -z "$auth" ] || rm -rf "$auth"
  if [ "$code" -ne 0 ] && [ "$switched" = 1 ]; then
    echo "deploy failed, going back to the previous images" >&2
    dc logs --no-log-prefix --tail 40 "$service" >&2 || true
    unset DOCKER_CONFIG
    restore || echo "ROLLBACK FAILED, staging needs a person" >&2
  fi
  exit "$code"
}
trap on_exit EXIT

# Job gửi GITHUB_TOKEN qua stdin, token chết khi job xong. Để trong thư mục tạm, không ghi đè lần
# `docker login` sẵn có của máy. Gõ tay (stdin là bàn phím) thì dùng lần login sẵn có đó.
if [ ! -t 0 ]; then
  token=$(cat)
  if [ -n "$token" ]; then
    auth=$(mktemp -d)
    export DOCKER_CONFIG=$auth
    docker login ghcr.io -u x-access-token --password-stdin <<<"$token" >/dev/null 2>&1 || die "GHCR login failed"
  fi
fi

# Backend mới có thể mang theo migration, mà migration thì không quay ngược được
if [ "$service" = backend ]; then bash scripts/backup.sh; fi

cp images.env images.previous.env
switched=1
sed -i "s|^\($key=[^@]*\)@sha256:.*|\1@$digest|" images.env
grep -q "^$key=.*@$digest\$" images.env || { echo "images.env has no $key line" >&2; exit 1; }

dc pull -q "$service"
up
echo "deployed $service $digest"
