package br.com.bymed.logistica.movement;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MovementService {

    private final MovementRepository repository;

    public MovementService(MovementRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Page<Movement> listar(String tipo, String pedidoNumero, String barcode, boolean incluirEstornadas, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 200));
        if (barcode != null && !barcode.isBlank()) return repository.findByBarcodeOrderByCreatedAtDesc(barcode.trim(), pageable);
        if (pedidoNumero != null && !pedidoNumero.isBlank()) return repository.findByPedidoNumeroOrderByCreatedAtDesc(pedidoNumero.trim(), pageable);
        if (tipo != null && !tipo.isBlank()) return repository.findByTipoIgnoreCaseOrderByCreatedAtDesc(tipo.trim(), pageable);
        return incluirEstornadas
            ? repository.findAllByOrderByCreatedAtDesc(pageable)
            : repository.findByEstornadaFalseOrderByCreatedAtDesc(pageable);
    }

    @Transactional(readOnly = true)
    public Movement buscar(Long id) {
        return repository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movimentação não encontrada."));
    }
}
