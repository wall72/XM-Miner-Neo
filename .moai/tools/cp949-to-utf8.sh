#!/usr/bin/env bash
# CP949 파일을 BOM 없는 UTF-8로 다시 쓴다(SPEC-20261222-source-utf8).
# 사용법: cp949-to-utf8.sh <file>...   |   cp949-to-utf8.sh --self-test
# 디코딩에 실패한 파일은 건드리지 않고 경로를 stderr에 출력하며, 끝에 0이 아닌 코드로 끝난다.
set -euo pipefail

convert() {
  local rc=0 f tmp
  for f in "$@"; do
    tmp=$(mktemp)
    if iconv -f CP949 -t UTF-8 -- "$f" >"$tmp" 2>/dev/null; then
      # cat으로 덮어써서 원본 파일의 모드와 inode를 그대로 둔다.
      cat -- "$tmp" >"$f"
    else
      printf '%s\n' "$f" >&2
      rc=1
    fi
    rm -f -- "$tmp"
  done
  return "$rc"
}

self_test() {
  local dir ok=0 rc
  dir=$(mktemp -d)
  trap 'rm -rf -- "$dir"' RETURN
  # "한글"의 CP949 바이트와 UTF-8 바이트.
  printf '\xc7\xd1\xb1\xdb\n' >"$dir/good.java"
  printf '\xed\x95\x9c\xea\xb8\x80\n' >"$dir/good.expected"
  # 0xFF는 CP949의 첫 바이트가 될 수 없어 iconv -f CP949가 거부한다(구현 단계에서 확인).
  printf '\xff\xff\n' >"$dir/bad.java"
  cp -- "$dir/bad.java" "$dir/bad.orig"

  if convert "$dir/good.java"; then
    if cmp -s "$dir/good.java" "$dir/good.expected"; then
      echo "self-test: good fixture converted to UTF-8"
    else
      echo "self-test: FAIL good fixture bytes differ" >&2; ok=1
    fi
  else
    echo "self-test: FAIL good fixture not converted" >&2; ok=1
  fi

  rc=0
  convert "$dir/bad.java" 2>/dev/null || rc=$?
  if [ "$rc" -ne 0 ] && cmp -s "$dir/bad.java" "$dir/bad.orig"; then
    echo "self-test: bad fixture rejected (exit $rc) and left unchanged"
  else
    echo "self-test: FAIL bad fixture exit=$rc or bytes changed" >&2; ok=1
  fi
  return "$ok"
}

if [ "$#" -eq 0 ]; then
  echo "usage: $0 <file>... | --self-test" >&2
  exit 2
fi
if [ "$1" = "--self-test" ]; then
  self_test
  exit $?
fi
convert "$@"
