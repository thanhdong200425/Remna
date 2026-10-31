#!/usr/bin/env bash
# Run on the staging server as the same user that owns the PM2 process.
set -Eeuo pipefail

# Load the whole function before pulling: git may replace this script on disk.
main() {
  local force=false
  case "${1:-}" in
    '') ;;
    --force) force=true ;;
    --help|-h)
      printf 'Usage: bash nestjs-backend/deploy/deploy.sh [--force]\n'
      printf 'Pull origin/main and deploy changed backend code to PM2 remnas-api.\n'
      printf '%s\n' '--force also rebuilds, runs Prisma, and restarts when code is unchanged.'
      return 0
      ;;
    *) printf 'Unknown argument: %s\n' "$1" >&2; return 1 ;;
  esac
  if (( $# > 1 )); then
    printf 'Expected at most one argument.\n' >&2
    return 1
  fi

  local tool
  for tool in git node yarn pm2 curl flock; do
    command -v "$tool" >/dev/null || { printf 'Missing command: %s\n' "$tool" >&2; return 1; }
  done
  [[ $(node --version) == v24.* ]] || { printf 'Node 24 is required.\n' >&2; return 1; }
  [[ $(yarn --version) == 1.22.22 ]] || { printf 'Yarn 1.22.22 is required.\n' >&2; return 1; }

  local script_dir repo_dir backend_dir state_dir state_file
  script_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
  repo_dir=$(git -C "$script_dir" rev-parse --show-toplevel)
  backend_dir="$repo_dir/nestjs-backend"
  cd -- "$repo_dir"
  state_dir=$(git rev-parse --absolute-git-dir)/remnas-deploy
  state_file="$state_dir/last-successful-commit"
  mkdir -p -- "$state_dir"
  exec 9>"$state_dir/deploy.lock"
  flock -n 9 || { printf 'Another deployment is running.\n' >&2; return 1; }

  [[ $(git branch --show-current) == main ]] || { printf 'Check out main before deploying.\n' >&2; return 1; }
  [[ -z $(git status --porcelain) ]] || { printf 'Working tree is dirty. Commit or remove local changes before deploying.\n' >&2; return 1; }
  [[ -f "$backend_dir/.env" ]] || { printf 'Missing nestjs-backend/.env; follow the staging runbook first.\n' >&2; return 1; }
  pm2 describe remnas-api 9>&- >/dev/null || { printf 'PM2 remnas-api must already exist; follow the first-start runbook.\n' >&2; return 1; }

  local stage='pull'
  trap 'deploy_status=$?; printf "Deployment failed during %s. Successful-deploy marker was not advanced; fix the error and rerun. No automatic code or database rollback was performed.\n" "${stage:-deployment}" >&2; exit "$deploy_status"' ERR
  printf 'Pulling origin/main...\n'
  git pull --ff-only --no-rebase origin main
  local target baseline=''
  target=$(git rev-parse HEAD)
  [[ "$target" == "$(git rev-parse FETCH_HEAD)" ]] || { printf 'Local main has unpublished commits; deploy origin/main only.\n' >&2; return 1; }
  if [[ -f "$state_file" ]]; then
    IFS= read -r baseline < "$state_file"
    [[ "$baseline" =~ ^[0-9a-f]{40}$ ]] && git cat-file -e "$baseline^{commit}" || {
      printf 'Invalid successful-deploy marker: %s\n' "$state_file" >&2
      return 1
    }
  fi

  local install=false generate=false migrate=false changed=false
  local diff_status
  if [[ -z "$baseline" ]]; then
    printf 'First scripted deployment: synchronizing dependencies and Prisma.\n'
    install=true; generate=true; migrate=true; changed=true
  else
    # Use the last successful deployment, not HEAD before pull: retries and manual pulls
    # must still detect dependencies/migrations that have not been deployed yet.
    local -a paths
    local group
    for group in backend dependencies schema migrations; do
      case "$group" in
        backend) paths=('nestjs-backend/') ;;
        dependencies) paths=('nestjs-backend/package.json' 'nestjs-backend/yarn.lock' 'nestjs-backend/.yarnrc' 'nestjs-backend/.npmrc') ;;
        schema) paths=('nestjs-backend/prisma/schema.prisma' 'nestjs-backend/prisma.config.ts') ;;
        migrations) paths=('nestjs-backend/prisma/migrations/' 'nestjs-backend/prisma.config.ts') ;;
      esac
      if git diff --quiet "$baseline" "$target" -- "${paths[@]}"; then
        continue
      else
        diff_status=$?
        [[ "$diff_status" == 1 ]] || return "$diff_status"
      fi
      case "$group" in
        backend) changed=true ;;
        dependencies) install=true ;;
        schema) generate=true; migrate=true ;;
        migrations) migrate=true ;;
      esac
    done
  fi
  [[ -d "$backend_dir/node_modules" ]] || install=true
  [[ -f "$backend_dir/src/generated/prisma/client.ts" ]] || generate=true
  if [[ "$install" == true ]]; then generate=true; fi
  if [[ "$force" == true ]]; then generate=true; migrate=true; changed=true; fi
  if [[ ! -f "$backend_dir/dist/src/main.js" ]]; then changed=true; fi

  if [[ "$changed" == false && "$install" == false && "$generate" == false && "$migrate" == false ]]; then
    printf 'Backend unchanged since the last successful deployment; skipping build and restart.\n'
    trap - ERR
    return 0
  fi

  cd -- "$backend_dir"
  if [[ "$install" == true ]]; then
    stage='dependency installation'
    # Nest CLI and Prisma are devDependencies, even on a NODE_ENV=production host.
    yarn install --frozen-lockfile --production=false
  fi
  if [[ "$generate" == true ]]; then
    stage='Prisma generation'
    yarn prisma:generate
  fi
  if [[ "$migrate" == true ]]; then
    stage='Prisma migrations'
    yarn db:migrate:deploy
  fi
  stage='build'
  yarn build
  stage='PM2 restart'
  # A PM2 daemon started by the CLI must not inherit and keep our deployment lock.
  pm2 restart deploy/ecosystem.config.cjs --only remnas-api --update-env 9>&-

  stage='readiness check'
  local attempt ready=false body
  for (( attempt=1; attempt<=30; attempt++ )); do
    if body=$(curl --fail --silent --show-error --max-time 2 http://127.0.0.1:3001/api/health/ready 2>/dev/null) && [[ "$body" == READY ]]; then
      ready=true
      break
    fi
    sleep 2
  done
  if [[ "$ready" != true ]]; then
    printf 'API did not become ready. Inspect: pm2 logs remnas-api --lines 50\n' >&2
    return 1
  fi

  stage='saving successful deployment'
  printf '%s\n' "$target" > "$state_file.tmp"
  mv -- "$state_file.tmp" "$state_file"
  trap - ERR
  printf 'Deployed %s; remnas-api is READY.\n' "$target"
}

main "$@"
