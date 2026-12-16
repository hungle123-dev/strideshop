import { defineConfig, globalIgnores } from 'eslint/config';
import nextVitals from 'eslint-config-next/core-web-vitals';
import nextTs from 'eslint-config-next/typescript';
import prettier from 'eslint-config-prettier/flat';

export default defineConfig([
  ...nextVitals,
  ...nextTs,
  prettier,
  {
    rules: {
      '@typescript-eslint/no-unused-vars': [
        'warn',
        { argsIgnorePattern: '^_', varsIgnorePattern: '^_', ignoreRestSiblings: true },
      ],
    },
  },
  // Ranh giới module (ADR-0009), giống ArchitectureTest bên backend:
  // app → features → shared; một feature dùng feature khác chỉ qua `index.ts` hoặc `server.ts`.
  // `app` còn được dùng `admin.ts`: màn hình quản trị, tách ra để trang của khách không tải theo.
  {
    files: ['src/**/*.{ts,tsx}'],
    rules: {
      'no-restricted-imports': [
        'error',
        {
          patterns: [
            {
              group: ['@/features/*/*', '!@/features/*/server', '!@/features/*/admin'],
              message:
                'Dùng feature khác qua index.ts (hoặc server.ts), không import sâu vào bên trong.',
            },
          ],
        },
      ],
    },
  },
  {
    files: ['src/shared/**/*.{ts,tsx}'],
    rules: {
      'no-restricted-imports': [
        'error',
        {
          patterns: [
            {
              group: ['@/features/**', '@/app/**'],
              message: 'shared không phụ thuộc features/app.',
            },
          ],
        },
      ],
    },
  },
  {
    files: ['src/features/**/*.{ts,tsx}'],
    rules: {
      'no-restricted-imports': [
        'error',
        {
          patterns: [
            {
              group: ['@/features/*/*', '!@/features/*/server'],
              message:
                'Dùng feature khác qua index.ts (hoặc server.ts), không import sâu vào bên trong.',
            },
            { group: ['@/app/**'], message: 'features không phụ thuộc app.' },
          ],
        },
      ],
    },
  },
  globalIgnores([
    '.next/**',
    'out/**',
    'build/**',
    'coverage/**',
    'next-env.d.ts',
    'src/shared/lib/api-schema.d.ts',
  ]),
]);
