#!/usr/bin/env bash
# 在仓库根目录执行，保留带相对时间的 Maven 日志，便于定位耗时的依赖请求。
set -euo pipefail

name=${1:-}
case "$name" in
  bom-runtime) args=() ;;
  bom-all) args=(-P extensions -DincludeTestScope=true) ;;
  *) echo "用法：$0 bom-runtime|bom-all" >&2; exit 2 ;;
esac

mkdir -p target/diagnostics
log="target/diagnostics/$name.log"
SECONDS=0
trap 'echo "$name 耗时 ${SECONDS}s，退出码 $?" | tee -a "$log"' EXIT

mvn -B -s tools/ci/maven-settings.xml "${args[@]}" \
  -Dorg.slf4j.simpleLogger.showDateTime=true \
  "org.cyclonedx:cyclonedx-maven-plugin:${CYCLONEDX_VERSION}:makeAggregateBom" \
  -DoutputFormat=json "-DoutputName=$name" -Dcyclonedx.skipAttach=true 2>&1 \
  | sed -u -E 's#(https?://)[^/[:space:]]+@#\1***@#g; s#(https?://[^?[:space:]]+)\?[^[:space:]]+#\1#g' \
  | tee "$log"

python3 - "target/$name.json" <<'PY' 2>&1 | tee -a "$log"
import json
import sys
from pathlib import Path

path = Path(sys.argv[1])
bom = json.loads(path.read_text(encoding="utf-8"))
components = bom.get("components")
if bom.get("bomFormat") != "CycloneDX" or not isinstance(components, list) or not components:
    sys.exit(f"{path} 不是有效的 CycloneDX 组件清单")
print(f"{path} 共 {len(components)} 个组件")
PY
