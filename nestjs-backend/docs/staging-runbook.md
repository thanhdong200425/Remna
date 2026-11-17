# Staging runbook

How to run the Remnas API at `https://staging.remnas.app` on the EC2 server `apps-prod`.

- Node runs under pm2. Caddy serves HTTPS. PostgreSQL and Redis run in Docker (`compose.yaml`).
- You run every command. Lines that start with `$` run on your Mac. All other lines run on the server.
- Run the parts in order the first time. Part 9 is for every later deploy.

## 0. Before you start

- `ssh apps-prod` works (it needs a valid `aws login`).
- The security group of the server opens ports 80 and 443. Port 3001 stays closed: Caddy talks to the API on `127.0.0.1`.
- You have these values ready. Keep them out of git and out of chat:
  - a paid Gemini API key (testers send real screenshots, and a free key may keep them);
  - a Resend API key, and a verified domain in Resend (see part 6);
  - the Google OAuth web client id (the same as `remna.googleWebClientId` in `android/local.properties`);
  - the service account JSON file and the Pub/Sub subscription name from `docs/play-billing-setup.md`.

## 1. DNS record

In Cloudflare, zone `remnas.app`, add:

| Type | Name      | Content         | Proxy status          |
| ---- | --------- | --------------- | --------------------- |
| A    | `staging` | `184.194.40.61` | DNS only (grey cloud) |

- Why "DNS only": Caddy must get the HTTPS certificate itself. A Cloudflare proxy also cuts requests after 100 s, and an analysis can take 125 s.
- Check: `$ dig +short staging.remnas.app` prints `184.194.40.61`.

## 2. Memory

Done on `apps-prod` (checked on 2026-10-14: a swap file of 2 GB is on).

The server has 1.8 GiB of RAM. `yarn install` and `yarn build` need more, so check the swap file:

```sh
swapon --show
free -h
```

If there is no swap of 2 GB:

```sh
sudo fallocate -l 2G /swapfile
sudo chmod 600 /swapfile
sudo mkswap /swapfile
sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
```

## 3. Software

Done on `apps-prod` (checked on 2026-10-14: Node 24.21, Yarn 1.22.22, pm2 7, Docker 29, Caddy 2.11 is running).

```sh
sudo apt-get update
sudo apt-get install -y git ca-certificates curl gnupg build-essential

# Docker (official script), then let `ubuntu` use it without sudo
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker ubuntu
# Log out and in again, so the group works: exit, then ssh apps-prod

# Node 24 and Yarn 1
curl -fsSL https://deb.nodesource.com/setup_24.x | sudo -E bash -
sudo apt-get install -y nodejs
sudo corepack enable
sudo npm install -g pm2

# Caddy (official apt repository)
sudo apt-get install -y debian-keyring debian-archive-keyring apt-transport-https
curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/gpg.key' | sudo gpg --dearmor -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt' | sudo tee /etc/apt/sources.list.d/caddy-stable.list
sudo apt-get update
sudo apt-get install -y caddy
```

Check: `node -v` prints `v24…`, `yarn -v` prints `1.22.22`, `docker ps` works, `caddy version` works.

## 4. Code

The server has a clone of the repository at `/home/ubuntu/Remna`. It reads GitHub with a read-only deploy key: `~/.ssh/github_remna_deploy`, set for `github.com` in `~/.ssh/config`.

- Staging runs `main` (decided 2026-10-14). Merge a pull request into `main` first, then deploy with part 9.

```sh
cd ~/Remna
git fetch origin
git checkout main
git pull
git log --oneline -1                # the same commit as on your Mac
```

- `~/.ssh/remnas_deploy` (and `.pub`) is not used. If it is not added on GitHub, delete it: `rm ~/.ssh/remnas_deploy ~/.ssh/remnas_deploy.pub`.

## 5. Folders and secrets

```sh
sudo mkdir -p /var/lib/remnas/screenshots /etc/remnas
sudo chown -R ubuntu:ubuntu /var/lib/remnas /etc/remnas
chmod 700 /var/lib/remnas/screenshots /etc/remnas
```

Copy the service account JSON from your Mac:

```sh
$ scp ~/Downloads/<service-account>.json apps-prod:/etc/remnas/play-service-account.json
```

```sh
chmod 600 /etc/remnas/play-service-account.json
```

## 6. Resend

- In Resend: Domains → Add `remnas.app`. Resend shows DNS records (SPF, DKIM, MX for `send.remnas.app`).
- Add those records in Cloudflare exactly as shown, with "DNS only".
- Wait until Resend says "Verified". Then create an API key with "Sending access" only.

## 7. The `.env` file

Make three new secrets:

```sh
openssl rand -base64 48   # JWT_ACCESS_SECRET
openssl rand -base64 48   # AUTH_HMAC_SECRET
openssl rand -hex 24      # POSTGRES_PASSWORD
```

Write `~/Remna/nestjs-backend/.env` (`nano .env`), then `chmod 600 .env`:

```sh
NODE_ENV=production
PORT=3001
TRUST_PROXY=loopback

POSTGRES_PORT=5433
POSTGRES_DB=remnas
POSTGRES_USER=remnas
POSTGRES_PASSWORD=<hex secret>
DATABASE_URL=postgresql://remnas:<hex secret>@127.0.0.1:5433/remnas?schema=public
REDIS_PORT=6380
REDIS_URL=redis://127.0.0.1:6380

SCREENSHOT_STORAGE_PATH=/var/lib/remnas/screenshots

AI_PROVIDER=claude
AI_FALLBACK_ENABLED=true
# Set the Claude key before AI_PROVIDER=claude. Without it, every analysis fails.
CLAUDE_API_KEY=<Claude Console API key>
CLAUDE_AI_MODEL=claude-haiku-5-5
# The fallback. It must be a paid key: it also gets real user screenshots.
GOOGLE_API_KEY=<paid Gemini key>
GOOGLE_AI_MODEL=gemini-3.5-flash-lite

JWT_ACCESS_SECRET=<secret 1>
AUTH_HMAC_SECRET=<secret 2>
GOOGLE_OAUTH_WEB_CLIENT_ID=<web client id>

EMAIL_TRANSPORT=resend
RESEND_API_KEY=<Resend key>
EMAIL_FROM=Remnas <team@remnas.app>
EMAIL_DAILY_CAP=90

SCAN_LIMIT_FREE_PER_WEEK=3
SCAN_LIMIT_PRO_PER_WEEK=30

GOOGLE_PLAY_PACKAGE_NAME=com.dong.remnas
GOOGLE_PLAY_PRODUCT_ID=remnas_pro
GOOGLE_PLAY_SERVICE_ACCOUNT_FILE=/etc/remnas/play-service-account.json
GOOGLE_PLAY_PUBSUB_SUBSCRIPTION=projects/<project id>/subscriptions/<subscription>
```

- `EMAIL_FROM` must use the domain you verified in Resend: `remnas.app`, not `send.remnas.app`. The `send.` records only carry the bounce address and SPF. With `send.remnas.app`, Resend answers 403 "domain is not verified", and the app cannot send codes.
- Do not set `DEV_PLAN_SWITCH`. Production mode refuses it.
- Do not copy `.env` from your Mac. It has local secrets.

## 8. First start

```sh
cd ~/Remna/nestjs-backend
docker compose up -d --wait postgres redis
yarn install --frozen-lockfile
yarn build
yarn db:migrate:deploy
pm2 start deploy/ecosystem.config.cjs
pm2 save
pm2 startup systemd -u ubuntu --hp /home/ubuntu   # run the sudo line it prints
curl -s http://127.0.0.1:3001/api/health/ready
```

The last line prints a JSON answer with `"status":"ok"`. Then Caddy:

```sh
sudo cp /home/ubuntu/Remna/nestjs-backend/deploy/Caddyfile /etc/caddy/Caddyfile
sudo caddy validate --config /etc/caddy/Caddyfile
sudo systemctl reload caddy
```

- The Caddyfile also imports `/etc/caddy/lexio*.caddy`, the site of the Lexio API on the same server.
  So copying this file keeps the Lexio site. Do not remove that line.

Check from your Mac:

```sh
$ curl -s https://staging.remnas.app/api/health/ready
```

- Caddy needs up to one minute for the first certificate.
- `pm2 logs remnas-api --lines 50` shows "Listening for Google Play notifications" when the Pub/Sub values are right.

## 9. Every later deploy

Run the deployment script **on the server**, as `ubuntu` (the user that owns `remnas-api`):

```sh
cd ~/Remna
bash nestjs-backend/deploy/deploy.sh
```

The first time, pull `main` manually to obtain the script. From then on it pulls for you. It can
also be invoked by its absolute path from any directory.

- Requires Node 24, Yarn 1.22.22, Git, PM2, curl and `flock` (Ubuntu's `util-linux` package).
  Complete the first-start steps above first: `.env`, PostgreSQL, Redis and the PM2 process must
  already exist. The script does not start or reconfigure Docker or Caddy.
- Requires a clean checkout on `main`. Pulls `origin/main` with fast-forward only; local commits,
  a diverged branch or local changes stop deployment. `.env` stays ignored and is never sourced
  as shell code. Concurrent runs are blocked by a file lock.
- The first scripted deployment installs dependencies, generates Prisma, applies committed
  migrations, builds and restarts PM2. Later runs compare against the **last successful deployment**
  recorded in `.git/remnas-deploy/last-successful-commit`, including when code was pulled manually
  or the previous deployment failed.
- Runs `yarn install --frozen-lockfile --production=false` when the backend's `package.json`,
  `yarn.lock`, `.yarnrc` or `.npmrc` changed, or `node_modules` is absent. Dev dependencies are
  needed for the Nest build and Prisma CLI, even on a production host.
- Runs `yarn prisma:generate` when the schema, Prisma configuration or dependencies changed,
  or the generated client is absent. The package's existing `postinstall` also generates Prisma
  during installation.
- Runs `yarn db:migrate:deploy` when the schema, Prisma configuration or migration directory
  changed. It applies only committed migrations and never resets data. Migration files must be
  created and reviewed during development, not on the server.
- Runs `yarn build`, then `pm2 restart deploy/ecosystem.config.cjs --only remnas-api --update-env`.
  The ecosystem file keeps one process and loads `.env` from `nestjs-backend/`.
- Polls `http://127.0.0.1:3001/api/health/ready` for `200 READY`, up to 30 attempts, two seconds
  apart, with a two-second request timeout. Advances the successful-deploy marker only after
  readiness succeeds. A failure exits with a nonzero status; later steps are not run.
- If the backend is unchanged and build dependencies/output are present, skips build and restart.
  For an `.env` edit or an intentional retry/rebuild without code changes, run:

  ```sh
  bash nestjs-backend/deploy/deploy.sh --force
  ```

If a command fails, fix the cause and rerun. If readiness fails, inspect
`pm2 logs remnas-api --lines 50`. The script does not roll back code or database migrations;
migrations may already have been applied when a later build or restart fails. Recovery must account
for the current database schema. It never writes the last-successful marker for a failed deploy.

The script can be checked locally without accessing staging:

```sh
cd nestjs-backend
bash -n deploy/deploy.sh
node --test deploy/deploy.test.mjs
```

These tests use temporary local Git repositories and stub Yarn, PM2, curl and flock. They do not
install dependencies, run real migrations, restart a service or contact the staging server.

## 10. Daily use

| What              | Command                                                                                                                        |
| ----------------- | ------------------------------------------------------------------------------------------------------------------------------ |
| Logs of the API   | `pm2 logs remnas-api`                                                                                                          |
| AI cost per call  | `pm2 logs remnas-api --lines 500 \| grep -A2 aiUsage`                                                                          |
| State of the API  | `pm2 status`                                                                                                                   |
| Logs of Caddy     | `sudo journalctl -u caddy -n 100`                                                                                              |
| Database shell    | `docker compose exec postgres psql -U remnas remnas`                                                                           |
| Feedback messages | `docker compose exec postgres psql -U remnas remnas -c 'select "createdAt", message from "Feedback" order by 1 desc limit 20'` |

## Not covered yet

- No database backup. Screenshots and data are lost if the disk is lost.
- One server and one API process. The hourly jobs and the notification listener need exactly one.
