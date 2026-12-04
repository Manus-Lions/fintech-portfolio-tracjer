package com.manuelleoni.portfolio.price;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/prices")
public class PriceController {

    private final PriceService service;

    public PriceController(PriceService service) {
        this.service = service;
    }

    /** Records a price: 201 Created for a new symbol and day, 200 OK when it replaces an existing price. */
    @PostMapping
    public ResponseEntity<PriceResponse> record(@Valid @RequestBody RecordPriceRequest request) {
        PriceService.RecordedPrice recorded = service.record(request);
        PriceResponse body = PriceResponse.from(recorded.snapshot());
        if (!recorded.created()) {
            return ResponseEntity.ok(body);
        }
        return ResponseEntity.created(URI.create("/api/prices/" + body.symbol())).body(body);
    }

    /** Price history of a symbol, most recent first; empty if the symbol was never priced. */
    @GetMapping("/{symbol}")
    public List<PriceResponse> history(@PathVariable String symbol) {
        return service.history(symbol).stream().map(PriceResponse::from).toList();
    }
}
