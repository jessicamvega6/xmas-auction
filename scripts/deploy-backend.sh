#!/usr/bin/env bash
# Builds and deploys the API (Lambda + DynamoDB) with AWS SAM.
# Usage: ADMIN_TOKEN=<long random secret> scripts/deploy-backend.sh
# The token is passed on the command line only; nothing secret is written to the repo.
set -euo pipefail
: "${ADMIN_TOKEN:?Set ADMIN_TOKEN (at least 16 characters), e.g. ADMIN_TOKEN=\$(openssl rand -hex 16)}"
cd "$(dirname "$0")/../infra"
sam build
sam deploy --stack-name xmas-auction --resolve-s3 --capabilities CAPABILITY_IAM \
  --no-confirm-changeset --parameter-overrides "AdminToken=$ADMIN_TOKEN"
aws cloudformation describe-stacks --stack-name xmas-auction \
  --query "Stacks[0].Outputs[?OutputKey=='ApiUrl'].OutputValue" --output text
