-- Hot dashboard queries only need operational rows created after a snapshot activation.
CREATE INDEX IF NOT EXISTS idx_lotes_transferencia_created_at
    ON lotes_transferencia (created_at);
CREATE INDEX IF NOT EXISTS idx_lotes_reenvio_created_at
    ON lotes_reenvio (created_at);
CREATE INDEX IF NOT EXISTS idx_ocorrencias_created_at
    ON ocorrencias (created_at DESC);

-- Filtered, newest-first lists.
CREATE INDEX IF NOT EXISTS idx_movimentacoes_active_created_at
    ON movimentacoes (created_at DESC)
    WHERE estornada = FALSE;
CREATE INDEX IF NOT EXISTS idx_movimentacoes_tipo_created_at
    ON movimentacoes (UPPER(tipo), created_at DESC);
CREATE INDEX IF NOT EXISTS idx_movimentacoes_pedido_created_at
    ON movimentacoes (pedido_numero, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_movimentacoes_barcode_created_at
    ON movimentacoes (barcode, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ocorrencias_status_created_at
    ON ocorrencias (UPPER(status), created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ocorrencias_pedido_created_at
    ON ocorrencias (pedido_numero, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_entradas_nf_item_created_at
    ON entradas_nf (item_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_entradas_nf_active_created_at
    ON entradas_nf (created_at DESC)
    WHERE estornada = FALSE;
CREATE INDEX IF NOT EXISTS idx_inventarios_status_created_at
    ON inventarios (UPPER(status), created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_log_usuario_timestamp
    ON audit_log (UPPER(usuario), timestamp DESC);
CREATE INDEX IF NOT EXISTS idx_audit_log_acao_timestamp
    ON audit_log (UPPER(acao), timestamp DESC);
CREATE INDEX IF NOT EXISTS idx_usuarios_email_upper
    ON usuarios (UPPER(email));

-- Dashboard snapshot duplicate detection.
CREATE INDEX IF NOT EXISTS idx_dashboard_imports_file_sha256
    ON dashboard_imports (file_sha256);
