#!/bin/sh
set -eu

export BOLGEMANA_E2E_PROJECT="bolgemana-e2e-$$"

compose() {
    docker compose --project-name "$BOLGEMANA_E2E_PROJECT" -f ../infra/docker-compose.e2e.yml "$@"
}

VITE_API_BASE_URL= npm run build
(cd ../backend && ./gradlew :api:bootJar :mail:bootJar)

trap 'compose down --volumes' EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
compose up --wait --wait-timeout 120
npm exec -- playwright test e2e
