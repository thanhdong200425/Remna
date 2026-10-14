// pm2 runs the Remnas API on the staging server.
// Start: pm2 start deploy/ecosystem.config.cjs (from nestjs-backend/)
//
// One instance only: the hourly jobs and the Google Play notification
// listener must run once.
const path = require('node:path');

module.exports = {
  apps: [
    {
      name: 'remnas-api',
      // `nest build` writes the entry here (see `start:prod` in package.json).
      script: 'dist/src/main.js',
      // The API reads `.env` from this folder.
      cwd: path.resolve(__dirname, '..'),
      instances: 1,
      exec_mode: 'fork',
      max_memory_restart: '600M',
      // Give open requests time to end on a restart.
      kill_timeout: 10000,
      time: true,
    },
  ],
};
