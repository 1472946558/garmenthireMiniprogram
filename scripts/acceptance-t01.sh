#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${BASE_URL:-http://127.0.0.1:18085/api/v1}"
PASS=0

check() {
  local name="$1"
  shift
  if "$@" >/tmp/garment-acceptance-result.json; then
    echo "PASS $name"
    PASS=$((PASS + 1))
  else
    echo "FAIL $name"
    cat /tmp/garment-acceptance-result.json || true
    exit 1
  fi
}

check "海珠区分页" curl -fsS "$BASE_URL/posts?siteId=2&userId=1&page=1&pageSize=20"
node -e "const x=require('/tmp/garment-acceptance-result.json'); if(x.code!==0||x.data.total<49||!x.data.hasMore) process.exit(1); console.log('  total='+x.data.total+' pageSize='+x.data.pageSize)"

check "番禺区隔离" curl -fsS "$BASE_URL/posts?siteId=3&page=1&pageSize=20"
node -e "const x=require('/tmp/garment-acceptance-result.json'); if(x.code!==0||x.data.list.some(p=>p.siteId!=='3')) process.exit(1); console.log('  total='+x.data.total)"

check "分类筛选" curl -fsS "$BASE_URL/posts?siteId=2&categoryId=1&page=1&pageSize=20"
node -e "const x=require('/tmp/garment-acceptance-result.json'); if(x.code!==0||x.data.list.some(p=>p.categoryId!=='1')) process.exit(1); console.log('  total='+x.data.total)"

check "客服配置" curl -fsS "$BASE_URL/config/public"
node -e "const x=require('/tmp/garment-acceptance-result.json'); if(x.data.serviceWechatId!=='fuzhuangxinxi') process.exit(1)"

check "置顶配置" curl -fsS "$BASE_URL/pin/config"
node -e "const x=require('/tmp/garment-acceptance-result.json'); if(x.data.priceFen!==1000) process.exit(1)"

echo "PASS summary: $PASS checks"
