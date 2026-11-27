CREATE UNIQUE INDEX IF NOT EXISTS uk_produtos_sku_ecommerce
    ON produtos (sku_ecommerce)
    WHERE sku_ecommerce IS NOT NULL AND sku_ecommerce <> '';

CREATE INDEX IF NOT EXISTS idx_movimentacoes_itens_json_gin
    ON movimentacoes USING GIN (itens_json);

CREATE INDEX IF NOT EXISTS idx_lotes_venda_pedidos_json_gin
    ON lotes_venda USING GIN (pedidos_json);
