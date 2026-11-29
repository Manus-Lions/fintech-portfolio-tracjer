package com.manuelleoni.portfolio.portfolio;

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

@RestController
@RequestMapping("/api/portfolios")
public class PortfolioController {

    private final PortfolioService service;

    public PortfolioController(PortfolioService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<PortfolioResponse> create(@Valid @RequestBody CreatePortfolioRequest request) {
        PortfolioResponse created = PortfolioResponse.from(service.create(request));
        return ResponseEntity.created(URI.create("/api/portfolios/" + created.id())).body(created);
    }

    @GetMapping
    public List<PortfolioResponse> list() {
        return service.findAll().stream().map(PortfolioResponse::from).toList();
    }

    @GetMapping("/{id}")
    public PortfolioResponse get(@PathVariable UUID id) {
        return PortfolioResponse.from(service.get(id));
    }
}
