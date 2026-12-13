import { spawn } from 'node:child_process';

/** Chạy một lệnh, in thẳng ra màn hình; lệnh lỗi thì dừng cả script. */
export function run(command, args, options = {}) {
  return new Promise((resolve, reject) => {
    // mvnw.cmd, pnpm.cmd trên Windows chỉ chạy được qua shell; mọi tham số ở đây do ta viết sẵn
    const shell = process.platform === 'win32';
    const child = spawn(command, args, { stdio: 'inherit', shell, ...options });
    child.on('error', reject);
    child.on('exit', (code) =>
      code === 0 ? resolve() : reject(new Error(`${command} exited with ${code}`)),
    );
  });
}
