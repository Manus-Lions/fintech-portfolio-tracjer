package com.manuelleoni.portfolio.portfolio;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.manuelleoni.portfolio.common.NotFoundException;

@Service
public class PortfolioService {

    private final PortfolioRepository portfolios;

    public PortfolioService(PortfolioRepository portfolios) {
        this.portfolios = portfolios;
    }

    @Transactional
    public Portfolio create(CreatePortfolioRequest request) {
        Portfolio portfolio = new Portfolio(request.name().trim(), request.baseCurrency().toUpperCase(Locale.ROOT));
        return portfolios.save(portfolio);
    }

    @Transactional(readOnly = true)
    public List<Portfolio> findAll() {
        return portfolios.findAllByOrderByCreatedAtAsc();
    }

    @Transactional(readOnly = true)
    public Portfolio get(UUID id) {
        return portfolios.findById(id)
                .orElseThrow(() -> new NotFoundException("Portfolio %s not found".formatted(id)));
    }
}
