#!/usr/bin/env bash
set -euo pipefail
: "${DOCKERHUB_USER:?Set DOCKERHUB_USER to the Docker Hub namespace}"
docker compose build clients print-orders notify
for pair in clients:clients print-orders:print-orders notify:notify; do
  service=${pair%%:*}
  image="$DOCKERHUB_USER/printing-${pair#*:}:1.0"
  docker tag "printing-system-$service" "$image"
  docker push "$image"
done
