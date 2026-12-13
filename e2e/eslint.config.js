import tseslint from 'typescript-eslint';

// Một luật duy nhất đáng giá ở đây: quên `await` trước một bước Playwright là nguồn test chập chờn
// hay gặp nhất, mà TypeScript không báo.
export default tseslint.config(
  { ignores: ['playwright-report', 'test-results', '*.js', 'scripts'] },
  {
    files: ['**/*.ts'],
    extends: [tseslint.configs.base],
    languageOptions: { parserOptions: { projectService: true } },
    rules: { '@typescript-eslint/no-floating-promises': 'error' },
  },
);
