#!/usr/bin/env bash
set -euo pipefail

suite="all"
browser="chromium"
headless="true"

usage() {
  cat <<'EOF'
Usage: ./run-tests.sh [options]

Options:
  --suite all|ui|api       Select all scenarios or a tagged test group (default: all)
  --browser chromium|firefox|webkit
                           Select the Playwright browser (default: chromium)
  --headed                 Show the browser (default: headless)
  --help                   Show this help
EOF
}

while (($#)); do
  case "$1" in
    --suite)
      (($# >= 2)) || { echo "Missing value for --suite" >&2; exit 2; }
      suite="$2"
      shift 2
      ;;
    --browser)
      (($# >= 2)) || { echo "Missing value for --browser" >&2; exit 2; }
      browser="$2"
      shift 2
      ;;
    --headed)
      headless="false"
      shift
      ;;
    --help|-h)
      usage
      exit 0
      ;;
    *)
      echo "Unknown option: $1" >&2
      usage >&2
      exit 2
      ;;
  esac
done

case "$suite" in
  all|ui|api) ;;
  *) echo "Unsupported suite '$suite'; choose all, ui, or api." >&2; exit 2 ;;
esac

case "$browser" in
  chromium|firefox|webkit) ;;
  *) echo "Unsupported browser '$browser'; choose chromium, firefox, or webkit." >&2; exit 2 ;;
esac

if [[ -z "${JAVA_HOME:-}" ]]; then
  if [[ -x /usr/libexec/java_home ]]; then
    JAVA_HOME="$(/usr/libexec/java_home -v '25+' 2>/dev/null || true)"
  fi
  if [[ -z "$JAVA_HOME" && -x /opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home/bin/java ]]; then
    JAVA_HOME="/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home"
  fi
  if [[ -n "$JAVA_HOME" ]]; then
    export JAVA_HOME
    export PATH="$JAVA_HOME/bin:$PATH"
  fi
fi

if [[ -z "${JAVA_HOME:-}" ]] && ! command -v java >/dev/null 2>&1; then
  echo "Java 25+ is required. Set JAVA_HOME to your JDK installation." >&2
  exit 1
fi

script_dir="$(cd -- "$(dirname -- "$0")" && pwd)"
cd "$script_dir"

maven_args=("-Dbrowser=$browser" "-Dheadless=$headless")
if [[ "$suite" != "all" ]]; then
  maven_args+=("-Dcucumber.filter.tags=@$suite")
fi

exec ./mvnw "${maven_args[@]}" test
