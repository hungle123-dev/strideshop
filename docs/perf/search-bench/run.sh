#!/usr/bin/env bash
# Chạy từ gốc repo, DB đã seed 15.000 sản phẩm: bash docs/perf/search-bench/run.sh [db]
set -euo pipefail
DB=${1:-strideshop}
C=strideshop-postgres-1
DIR=docs/perf/search-bench
docker exec -i $C psql -U app -d "$DB" -q < $DIR/setup.sql
for f in $DIR/b/*.sql $DIR/c/*.sql; do
  n=$(basename "$(dirname "$f")")-$(basename "$f" .sql)
  docker cp "$f" $C:/tmp/$n.sql >/dev/null
  MSYS_NO_PATHCONV=1 docker exec $C sh -c "cd /tmp && rm -f pgbench_log.* && pgbench -n -c ${CLIENTS:-4} -j ${CLIENTS:-4} -T 15 -U app -l -f /tmp/$n.sql $DB >/dev/null 2>&1 && cat pgbench_log.* | awk '{print \$3/1000}' | sort -n | awk -v n=$n '{a[NR]=\$1} END {printf \"%-24s %6d  p50 %6.1f  p95 %6.1f  p99 %6.1f  max %6.1f ms\n\", n, NR, a[int(NR*0.5)], a[int(NR*0.95)], a[int(NR*0.99)], a[NR]}'"
done
docker exec $C psql -U app -d "$DB" -qc "DROP SCHEMA search_bench CASCADE"
