package br.com.bymed.logistica.inventory;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class InventoryService {
    private final InventoryRepository repository;

    public InventoryService(InventoryRepository repository) {
        this.repository = repository;
    }

    public List<Inventory> listar(String status) {
        if (status != null && !status.isBlank()) {
            return repository.findByStatusIgnoreCaseOrderByCreatedAtDesc(status);
        }
        return repository.findAllByOrderByCreatedAtDesc();
    }

    public Inventory buscar(Long id) {
        return repository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventário não encontrado."));
    }

    @Transactional
    public Inventory criar(InventoryRequest request) {
        Inventory inventory = new Inventory();
        inventory.contagensJson = request.contagensJson();
        inventory.ajustesJson = request.ajustesJson();
        inventory.usuarioNome = request.usuarioNome();
        inventory.status = "PENDENTE";
        return repository.save(inventory);
    }

    @Transactional
    public Inventory aprovar(Long id, String nomeAprovador) {
        Inventory inventory = repository.findByIdForUpdate(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Inventário não encontrado."
            ));
        validarPendente(inventory);

        inventory.status = "APROVADO";
        inventory.aprovadoPorNome = nomeAprovador;
        inventory.aprovadoAt = LocalDateTime.now();

        return repository.save(inventory);
    }

    @Transactional
    public Inventory rejeitar(Long id, String motivo) {
        Inventory inventory = repository.findByIdForUpdate(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Inventário não encontrado."
            ));
        validarPendente(inventory);

        if (motivo == null || motivo.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o motivo da rejeição.");
        }

        inventory.status = "REJEITADO";
        inventory.rejeitadoMotivo = motivo.trim();

        return repository.save(inventory);
    }

    private void validarPendente(Inventory inventory) {
        if (!"PENDENTE".equalsIgnoreCase(inventory.status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este inventário já foi processado.");
        }
    }
}
