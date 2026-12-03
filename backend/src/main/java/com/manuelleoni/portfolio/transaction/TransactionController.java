package com.manuelleoni.portfolio.transaction;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.manuelleoni.portfolio.position.ValuedPosition;

@RestController
@RequestMapping("/api/portfolios/{portfolioId}")
public class TransactionController {

    private final TransactionService service;

    public TransactionController(TransactionService service) {
        this.service = service;
    }

    @PostMapping("/transactions")
    public ResponseEntity<TransactionResponse> record(@PathVariable UUID portfolioId,
                                                      @Valid @RequestBody CreateTransactionRequest request) {
        TransactionResponse created = TransactionResponse.from(service.record(portfolioId, request));
        URI location = URI.create("/api/portfolios/%s/transactions/%s".formatted(portfolioId, created.id()));
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/transactions")
    public List<TransactionResponse> list(@PathVariable UUID portfolioId) {
        return service.list(portfolioId).stream().map(TransactionResponse::from).toList();
    }

    @GetMapping("/positions")
    public List<ValuedPosition> positions(@PathVariable UUID portfolioId) {
        return service.positions(portfolioId);
    }
}
