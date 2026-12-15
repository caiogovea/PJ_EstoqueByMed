import { test, expect } from '@playwright/test';

test('General dashboard responsive at desktop, tablet and mobile widths', async ({ page }) => {
  const sample = {
    importacao: { status: 'ACTIVE', arquivo: 'snapshot.xlsx', origem: 'Exportação atual; LotesVenda contém histórico parcial.' },
    vendas: { faturamento: 12345, pedidosEnviados: 120, produtosEnviados: 340, ticketMedio: 102.87, mediaPedidosDia: 4, funil: { recebidos: 145, separados: 25, bipados: 120, expedidos: 120, entregues: 'n/d' }, porMes: [{ mes: '2026-01', pedidos: 50, faturamento: 5000 }], porUf: [{ uf: 'SP', pedidos: 50 }], top10Produtos: [{ sku: 'SKU-1', produto: 'Produto exemplo', qtd: 200, mediaMes: 20 }], produtosSemVenda: { sem30d: 'n/d', sem60d: 'n/d', sem90d: 'n/d', nunca: 'histórico insuficiente', itens: [{ produto: 'Produto sem evidência', sku: 'SKU-2', faixa: 'Histórico insuficiente', ultimaVenda: 'Não disponível' }] }, produtosFiltro: [{ sku: 'SKU-1', nome: 'Produto exemplo' }] },
    ocorrencias: { total: 8, reenvios: 3, devolucoes: 2, slaMedioDias: 'n/d', custoDevolucoes: 20, custoReenvios: 30, custoTotalFalhas: 50, porTipo: { Avaria: 5 }, detalhadas: [], periodoAplicado: true },
    operacional: { lotesEmAberto: 4, pedidosEmAberto: 6, leadTimeHoras: 2.5, custoFrete: 80, reenviosBipados: 3, reenviosReservados: 2, transferenciasBipadas: 5, transferenciasReservadas: 1, transferenciaPorSetor: { TI: 3 }, reenviosPorStatus: { bipado: 3, reservado: 2 }, transferenciasPorStatus: { bipado: 5 }, modalidadeCusto: [{ modalidade: 'PAC', pedidos: 4 }], reenviosPorMes: [{ mes: '2026-01', quantidade: 3 }], transferenciasPorMes: [{ mes: '2026-01', quantidade: 5 }], estoque: { zerados: 2, criticos: 4, ok: 8, bons: 12, fisico: 200, disponivel: 180 }, ciclosConcluidos: 15 },
    snapshotEstoque: { itens: 26, cobertura: 'n/d', taxaRuptura: 7.7 },
  };
  await page.route('**/api/**', async (route) => {
    const path = new URL(route.request().url()).pathname;
    let body = {};
    if (path.endsWith('/auth/me')) body = { id: 1, nome: 'Admin byMED', iniciais: 'AB', role: 'administrador', email: 'admin@example.com', ativo: true };
    else if (path.endsWith('/dashboard-imports/active')) body = { id: 'snapshot-1', active: true, status: 'ACTIVE', fileName: 'snapshot.xlsx', activatedAt: '2026-12-09T12:00:00', rowCounts: {}, report: {} };
    else if (path.endsWith('/dashboard-imports/history')) body = [];
    else if (path.endsWith('/dashboard/general')) body = sample;
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(body) });
  });
  await page.emulateMedia({ colorScheme: 'light' });
  for (const [name, width, height] of [['desktop', 1440, 900], ['tablet', 768, 1024], ['mobile', 390, 844]]) {
    await test.step(name, async () => {
      await page.setViewportSize({ width, height });
      await page.goto('/dashboard-geral', { waitUntil: 'networkidle' });
      await expect(page.getByRole('heading', { name: 'Dashboard Geral', exact: true })).toBeVisible();
      await expect(page.getByText('VENDAS: HISTÓRICO PARCIAL')).toBeVisible();
      const dimensions = await page.evaluate(() => ({ viewport: innerWidth, document: document.documentElement.scrollWidth, body: document.body.scrollWidth }));
      expect(dimensions.document, `${name} document width`).toBeLessThanOrEqual(width);
      expect(dimensions.body, `${name} body width`).toBeLessThanOrEqual(width);
      await page.screenshot({ path: `/tmp/bymed-dashboard-${name}.png`, fullPage: true, animations: 'disabled' });
    });
  }
});
