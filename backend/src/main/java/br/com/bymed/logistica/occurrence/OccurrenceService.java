package br.com.bymed.logistica.occurrence;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class OccurrenceService {
    private final OccurrenceRepository repository;

    public OccurrenceService(OccurrenceRepository repository) {
        this.repository = repository;
    }

    public List<Occurrence> listar(String status, String pedidoNumero) {
        if (pedidoNumero != null && !pedidoNumero.isBlank()) {
            return repository.findByPedidoNumeroOrderByCreatedAtDesc(pedidoNumero);
        }
        if (status != null && !status.isBlank()) {
            return repository.findByStatusIgnoreCaseOrderByCreatedAtDesc(status);
        }
        return repository.findAllByOrderByCreatedAtDesc();
    }

    public Occurrence buscar(Long id) {
        return repository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ocorrência não encontrada."));
    }

    @Transactional
    public Occurrence criar(OccurrenceRequest request) {
        Occurrence occurrence = new Occurrence();
        atualizarDados(occurrence, request);
        occurrence.status = "ABERTA";
        return repository.save(occurrence);
    }

    @Transactional
    public Occurrence atualizar(Long id, OccurrenceRequest request) {
        Occurrence occurrence = buscar(id);
        atualizarDados(occurrence, request);
        return repository.save(occurrence);
    }

    @Transactional
    public Occurrence atualizarStatus(Long id, String status) {
        Occurrence occurrence = buscar(id);
        if (status == null || status.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o status.");
        }

        occurrence.status = status.trim().toUpperCase();

        if ("CONCLUIDA".equals(occurrence.status) || "RESOLVIDA".equals(occurrence.status)) {
            occurrence.concluidaAt = LocalDateTime.now();
        } else {
            occurrence.concluidaAt = null;
        }

        return repository.save(occurrence);
    }

    private void atualizarDados(Occurrence o, OccurrenceRequest r) {
        o.linkTicket = r.linkTicket();
        o.pedidoNumero = r.pedidoNumero();
        o.produto = r.produto();
        o.tipo = r.tipo();
        o.descricao = r.descricao();
        o.precisaDevolucao = Boolean.TRUE.equals(r.precisaDevolucao());
        o.rastreioDevolucao = r.rastreioDevolucao();
        o.custoDevolucao = r.custoDevolucao();
        o.codigoReenvio = r.codigoReenvio();
        o.custoReenvio = r.custoReenvio();
        o.slaDias = r.slaDias();
    }
}
