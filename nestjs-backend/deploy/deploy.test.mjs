import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import {
  appendFileSync,
  existsSync,
  mkdirSync,
  mkdtempSync,
  readFileSync,
  rmSync,
  writeFileSync,
} from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';

const script = fileURLToPath(new URL('./deploy.sh', import.meta.url));

function fixture(t) {
  const root = mkdtempSync(path.join(tmpdir(), 'remnas-deploy-test-'));
  t.after(() => rmSync(root, { recursive: true, force: true }));
  const origin = path.join(root, 'origin.git');
  const seed = path.join(root, 'seed');
  const checkout = path.join(root, 'checkout');
  const bin = path.join(root, 'bin');
  const log = path.join(root, 'commands.log');
  const env = {
    ...process.env,
    GIT_CONFIG_NOSYSTEM: '1',
    GIT_CONFIG_GLOBAL: '/dev/null',
    GIT_TERMINAL_PROMPT: '0',
    PATH: `${bin}:${process.env.PATH}`,
    DEPLOY_TEST_LOG: log,
  };
  mkdirSync(bin);
  mkdirSync(seed);
  function git(cwd, ...args) {
    const result = spawnSync('git', args, { cwd, env, encoding: 'utf8' });
    assert.equal(result.status, 0, result.stderr);
    return result.stdout.trim();
  }
  function write(relative, value) {
    const target = path.join(seed, relative);
    mkdirSync(path.dirname(target), { recursive: true });
    writeFileSync(target, value);
  }
  git(root, 'init', '--bare', '--initial-branch=main', origin);
  git(seed, 'init', '--initial-branch=main');
  git(seed, 'config', 'user.email', 'deploy-test@example.test');
  git(seed, 'config', 'user.name', 'Deploy test');
  git(seed, 'config', 'commit.gpgsign', 'false');
  write(
    '.gitignore',
    '.env\nnode_modules/\ndist/\nnestjs-backend/src/generated/\n',
  );
  write('nestjs-backend/package.json', '{"name":"deploy-fixture"}\n');
  write('nestjs-backend/yarn.lock', '# fixture\n');
  write('nestjs-backend/prisma/schema.prisma', '// fixture\n');
  write(
    'nestjs-backend/prisma/migrations/initial/migration.sql',
    '-- fixture\n',
  );
  write('nestjs-backend/src/main.ts', '// initial\n');
  write('nestjs-backend/deploy/deploy.sh', readFileSync(script, 'utf8'));
  git(seed, 'add', '.');
  git(seed, 'commit', '-m', 'Initial fixture');
  git(seed, 'remote', 'add', 'origin', origin);
  git(seed, 'push', '-u', 'origin', 'main');
  git(root, 'clone', origin, checkout);
  writeFileSync(path.join(checkout, 'nestjs-backend/.env'), '# synthetic\n');

  function mock(name, body) {
    writeFileSync(
      path.join(bin, name),
      `#!/usr/bin/env bash\nset -eu\n${body}\n`,
      {
        mode: 0o755,
      },
    );
  }
  mock(
    'yarn',
    `if [[ "$1" == --version ]]; then echo 1.22.22; exit 0; fi
printf 'yarn:%s\\n' "$*" >> "$DEPLOY_TEST_LOG"
[[ "\${DEPLOY_TEST_FAIL:-}" != "$1" ]] || exit 9
case "$1" in
  install) mkdir -p node_modules ;;
  prisma:generate) mkdir -p src/generated/prisma; touch src/generated/prisma/client.ts ;;
  build) mkdir -p dist/src; touch dist/src/main.js ;;
esac`,
  );
  mock(
    'pm2',
    `if [[ "$1" == describe ]]; then exit 0; fi
printf 'pm2:%s\\n' "$*" >> "$DEPLOY_TEST_LOG"
[[ "\${DEPLOY_TEST_FAIL:-}" != restart ]] || exit 9`,
  );
  mock('flock', '[[ "${DEPLOY_TEST_LOCKED:-}" != 1 ]]');
  mock(
    'curl',
    '[[ "${DEPLOY_TEST_FAIL:-}" != ready ]] || exit 22; printf "%s\\n" "${DEPLOY_TEST_READY_BODY:-READY}"',
  );
  mock('sleep', ':');

  function deploy(overrides = {}, args = []) {
    writeFileSync(log, '');
    const result = spawnSync(
      'bash',
      [path.join(checkout, 'nestjs-backend/deploy/deploy.sh'), ...args],
      { cwd: root, env: { ...env, ...overrides }, encoding: 'utf8' },
    );
    return {
      ...result,
      commands: readFileSync(log, 'utf8').trim().split('\n').filter(Boolean),
    };
  }
  function push(relative, value = '// changed\n') {
    write(relative, value);
    git(seed, 'add', '.');
    git(seed, 'commit', '-m', `Change ${relative}`);
    git(seed, 'push', 'origin', 'main');
  }
  const marker = path.join(
    checkout,
    '.git/remnas-deploy/last-successful-commit',
  );
  function successful() {
    const result = deploy();
    assert.equal(result.status, 0, result.stdout + result.stderr);
    return result;
  }
  return { checkout, git, push, deploy, successful, marker };
}

const restart =
  'pm2:restart deploy/ecosystem.config.cjs --only remnas-api --update-env';
const install = 'yarn:install --frozen-lockfile --production=false';

test('first deployment installs, generates, migrates, builds and restarts', (t) => {
  const f = fixture(t);
  assert.deepEqual(f.successful().commands, [
    install,
    'yarn:prisma:generate',
    'yarn:db:migrate:deploy',
    'yarn:build',
    restart,
  ]);
  assert.equal(
    readFileSync(f.marker, 'utf8').trim(),
    f.git(f.checkout, 'rev-parse', 'HEAD'),
  );
});

test('unchanged backend and unrelated Android updates skip deployment', (t) => {
  const f = fixture(t);
  f.successful();
  assert.deepEqual(f.successful().commands, []);
  f.push('android/notes.txt', 'Android only\n');
  assert.deepEqual(f.successful().commands, []);
});

test('backend source updates only build and restart', (t) => {
  const f = fixture(t);
  f.successful();
  f.push('nestjs-backend/src/main.ts');
  assert.deepEqual(f.successful().commands, ['yarn:build', restart]);
});

for (const name of ['package.json', 'yarn.lock']) {
  test(`${name} updates install dependencies and generate Prisma`, (t) => {
    const f = fixture(t);
    f.successful();
    f.push(`nestjs-backend/${name}`);
    assert.deepEqual(f.successful().commands, [
      install,
      'yarn:prisma:generate',
      'yarn:build',
      restart,
    ]);
  });
}

test('schema updates generate and migrate; migration-only changes just migrate', (t) => {
  const f = fixture(t);
  f.successful();
  f.push('nestjs-backend/prisma/schema.prisma');
  assert.deepEqual(f.successful().commands, [
    'yarn:prisma:generate',
    'yarn:db:migrate:deploy',
    'yarn:build',
    restart,
  ]);
  f.push(
    'nestjs-backend/prisma/migrations/second/migration.sql',
    '-- second\n',
  );
  assert.deepEqual(f.successful().commands, [
    'yarn:db:migrate:deploy',
    'yarn:build',
    restart,
  ]);
});

test('manual pulls do not hide pending dependency or migration changes', (t) => {
  const f = fixture(t);
  f.successful();
  f.push('nestjs-backend/yarn.lock');
  f.push(
    'nestjs-backend/prisma/migrations/second/migration.sql',
    '-- second\n',
  );
  f.git(f.checkout, 'pull', '--ff-only', 'origin', 'main');
  assert.deepEqual(f.successful().commands, [
    install,
    'yarn:prisma:generate',
    'yarn:db:migrate:deploy',
    'yarn:build',
    restart,
  ]);
});

for (const failure of [
  'install',
  'prisma:generate',
  'db:migrate:deploy',
  'build',
  'restart',
  'ready',
]) {
  test(`${failure} failure preserves the marker and the next run retries`, (t) => {
    const f = fixture(t);
    f.successful();
    const old = readFileSync(f.marker, 'utf8');
    f.push('nestjs-backend/yarn.lock');
    f.push(
      'nestjs-backend/prisma/migrations/second/migration.sql',
      '-- second\n',
    );
    const failed = f.deploy({ DEPLOY_TEST_FAIL: failure });
    assert.notEqual(failed.status, 0, failed.stdout + failed.stderr);
    assert.equal(readFileSync(f.marker, 'utf8'), old);
    if (!['restart', 'ready'].includes(failure)) {
      assert.ok(!failed.commands.includes(restart));
    }
    assert.deepEqual(f.successful().commands, [
      install,
      'yarn:prisma:generate',
      'yarn:db:migrate:deploy',
      'yarn:build',
      restart,
    ]);
  });
}

test('force redeploys unchanged code and missing generated files are repaired', (t) => {
  const f = fixture(t);
  f.successful();
  const forced = f.deploy({}, ['--force']);
  assert.equal(forced.status, 0, forced.stderr);
  assert.deepEqual(forced.commands, [
    'yarn:prisma:generate',
    'yarn:db:migrate:deploy',
    'yarn:build',
    restart,
  ]);
  rmSync(path.join(f.checkout, 'nestjs-backend/src/generated'), {
    recursive: true,
  });
  assert.deepEqual(f.successful().commands, [
    'yarn:prisma:generate',
    'yarn:build',
    restart,
  ]);
});

test('dirty checkout, wrong branch, and an active deploy lock stop before pulling', (t) => {
  const f = fixture(t);
  const before = f.git(f.checkout, 'rev-parse', 'HEAD');
  f.push('nestjs-backend/src/main.ts');
  appendFileSync(
    path.join(f.checkout, 'nestjs-backend/src/main.ts'),
    '// local\n',
  );
  assert.notEqual(f.deploy().status, 0);
  f.git(f.checkout, 'restore', 'nestjs-backend/src/main.ts');
  f.git(f.checkout, 'checkout', '-b', 'feature');
  assert.notEqual(f.deploy().status, 0);
  f.git(f.checkout, 'checkout', 'main');
  assert.notEqual(f.deploy({ DEPLOY_TEST_LOCKED: '1' }).status, 0);
  assert.equal(f.git(f.checkout, 'rev-parse', 'HEAD'), before);
  assert.ok(!existsSync(f.marker));
});

test('missing dependencies or build output are repaired without a code change', (t) => {
  const f = fixture(t);
  f.successful();
  rmSync(path.join(f.checkout, 'nestjs-backend/node_modules'), {
    recursive: true,
  });
  assert.deepEqual(f.successful().commands, [
    install,
    'yarn:prisma:generate',
    'yarn:build',
    restart,
  ]);
  rmSync(path.join(f.checkout, 'nestjs-backend/dist'), { recursive: true });
  assert.deepEqual(f.successful().commands, ['yarn:build', restart]);
});

test('an HTTP success without READY does not mark the deployment successful', (t) => {
  const f = fixture(t);
  const failed = f.deploy({ DEPLOY_TEST_READY_BODY: 'NOT_READY' });
  assert.notEqual(failed.status, 0);
  assert.ok(!existsSync(f.marker));
});

test('unpublished local commits are not deployed', (t) => {
  const f = fixture(t);
  appendFileSync(
    path.join(f.checkout, 'nestjs-backend/src/main.ts'),
    '// local\n',
  );
  f.git(f.checkout, 'add', '.');
  f.git(
    f.checkout,
    '-c',
    'user.name=Deploy test',
    '-c',
    'user.email=deploy-test@example.test',
    '-c',
    'commit.gpgsign=false',
    'commit',
    '-m',
    'Local commit',
  );
  const failed = f.deploy();
  assert.notEqual(failed.status, 0);
  assert.match(failed.stderr, /unpublished commits/);
  assert.deepEqual(failed.commands, []);
  assert.ok(!existsSync(f.marker));
});
