import { test, expect } from '@playwright/test';

const routes = [
  ['login', '/login'],
  ['dashboard-estoque', '/dashboard-estoque'],
  ['dashboard-geral', '/dashboard-geral'],
  ['estoque', '/estoque'],
  ['registro', '/registro'],
  ['movimentacoes', '/movimentacoes'],
  ['ocorrencias', '/ocorrencias'],
  ['usuarios', '/usuarios'],
  ['guia', '/guia'],
];

test('captures the main byMED pages in Chromium', async ({ page }) => {
  let currentRoute = '';
  await page.route('**/api/**', async (route) => {
    const path = new URL(route.request().url()).pathname;
    let body = [];

    if (path.endsWith('/auth/me')) {
      if (currentRoute === '/login') {
        await route.fulfill({ status: 401, contentType: 'application/json', body: JSON.stringify({ message: 'Sessão não iniciada' }) });
        return;
      }
      body = { id: 1, nome: 'Auditoria byMED', iniciais: 'AB', role: 'administrador', email: 'auditoria@bymed.local', ativo: true };
    } else if (path.endsWith('/auth/csrf')) {
      body = { token: 'playwright-audit-token' };
    } else if (path.endsWith('/dashboard/stock')) {
      body = {};
    } else if (path.endsWith('/dashboard/general')) {
      body = { vendas: {}, ocorrencias: {}, operacional: {} };
    } else if (path.endsWith('/movements')) {
      body = { content: [], totalPages: 0, totalElements: 0, number: 0, size: 20 };
    }

    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(body) });
  });

  for (const [name, path] of routes) {
    await test.step(`capture ${name}`, async () => {
      currentRoute = path;
      await page.goto(path, { waitUntil: 'networkidle' });
      await expect(page.locator('body')).toBeVisible();
      await page.screenshot({ path: `artifacts/playwright/${name}.png`, fullPage: true, animations: 'disabled' });
    });
  }
});
