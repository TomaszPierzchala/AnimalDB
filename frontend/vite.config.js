import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import { execSync } from 'node:child_process';

const gitCommitHash = execSync('git rev-parse --short HEAD')
    .toString().trim();
const gitCommitDate = execSync('git log -1 --format=%cI')
    .toString().trim();

// https://vite.dev/config/
export default defineConfig({
    plugins: [react()],
    define: {
        __GIT_COMMIT_HASH__: JSON.stringify(gitCommitHash),
        __GIT_COMMIT_DATE__: JSON.stringify(gitCommitDate),
    },
})
