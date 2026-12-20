#!/usr/bin/env bash
# SRCH-03. Chạy từ gốc repo, trên DB đã có V34 và chỉ mục đã dựng (app chạy ít nhất một lần):
#   bash docs/perf/search-bench/suggest/run.sh [db]
set -euo pipefail
DB=${1:-strideshop}
C=strideshop-postgres-1
docker exec $C psql -U app -d "$DB" -q -c "VACUUM ANALYZE search.listing" -c "VACUUM ANALYZE search.word"
for f in docs/perf/search-bench/suggest/*.sql; do
  n=suggest-$(basename "$f" .sql)
  docker cp "$f" $C:/tmp/$n.sql >/dev/null
  MSYS_NO_PATHCONV=1 docker exec $C sh -c "cd /tmp && rm -f pgbench_log.* && pgbench -n -c ${CLIENTS:-4} -j ${CLIENTS:-4} -T 15 -U app -l -f /tmp/$n.sql $DB >/dev/null 2>&1 && cat pgbench_log.* | awk '{print \$3/1000}' | sort -n | awk -v n=$n '{a[NR]=\$1} END {printf \"%-24s %6d  p50 %6.1f  p95 %6.1f  p99 %6.1f  max %6.1f ms\n\", n, NR, a[int(NR*0.5)], a[int(NR*0.95)], a[int(NR*0.99)], a[NR]}'"
done
