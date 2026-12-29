#!/usr/bin/env bash
set -Eeuo pipefail

default_image="ghcr.io/theovoisin/f2b:latest"

usage() {
  echo "Usage:" >&2
  echo "  $0 local" >&2
  echo "  $0 push [registry/image:tag]" >&2
}

mode="${1:-}"
case "$mode" in
  local)
    if [[ "$#" -ne 1 ]]; then
      usage
      exit 2
    fi
    image="$default_image"
    ;;
  push)
    if [[ "$#" -gt 2 || ( "$#" -eq 2 && -z "${2:-}" ) ]]; then
      usage
      exit 2
    fi
    image="${2:-$default_image}"
    ;;
  *)
    usage
    exit 2
    ;;
esac

if ! command -v docker >/dev/null 2>&1; then
  echo "Error: Docker is not installed or not available in PATH." >&2
  exit 1
fi

if ! docker compose version >/dev/null 2>&1; then
  echo "Error: Docker Compose v2 is required." >&2
  exit 1
fi

script_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
cd "$script_dir"
mkdir -p config data
export FILBLEU_IMAGE="$image"

echo "Building $image..."
docker compose build --pull fil-bleu-box

if [[ "$mode" == "local" ]]; then
  echo "Starting $image locally..."
  docker compose up -d --no-build --force-recreate fil-bleu-box
  echo "The application is available at http://localhost:8080/."
else
  echo "Pushing $image..."
  docker push "$image"
  echo "Push complete."
fi
