package com.manuelleoni.portfolio.price;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.manuelleoni.portfolio.position.PriceQuote;

@Service
public class PriceService {

    private final PriceSnapshotRepository snapshots;

    public PriceService(PriceSnapshotRepository snapshots) {
        this.snapshots = snapshots;
    }

    /** Outcome of {@link #record}: the stored snapshot and whether it is new or replaced an existing one. */
    public record RecordedPrice(PriceSnapshot snapshot, boolean created) {
    }

    /**
     * Records the price of a symbol on a day. Recording again for the same symbol and day replaces
     * the previous price, so the operation is idempotent.
     */
    @Transactional
    public RecordedPrice record(RecordPriceRequest request) {
        String symbol = normalize(request.symbol());
        return snapshots.findBySymbolAndPriceDate(symbol, request.priceDate())
                .map(existing -> {
                    existing.correct(request.price());
                    return new RecordedPrice(existing, false);
                })
                .orElseGet(() -> new RecordedPrice(
                        snapshots.save(new PriceSnapshot(symbol, request.priceDate(), request.price())), true));
    }

    /** All recorded prices of a symbol, most recent first. */
    @Transactional(readOnly = true)
    public List<PriceSnapshot> history(String symbol) {
        return snapshots.findBySymbolOrderByPriceDateDesc(normalize(symbol));
    }

    /** The latest quote of each given symbol; symbols never priced are absent from the map. */
    @Transactional(readOnly = true)
    public Map<String, PriceQuote> latestQuotes(Collection<String> symbols) {
        if (symbols.isEmpty()) {
            return Map.of();
        }
        return snapshots.findLatestBySymbolIn(symbols).stream()
                .collect(Collectors.toMap(PriceSnapshot::getSymbol, PriceSnapshot::toQuote));
    }

    /**
     * Every recorded quote of the given symbols up to a day, inclusive, grouped by symbol; symbols
     * never priced in that period are absent from the map.
     */
    @Transactional(readOnly = true)
    public Map<String, List<PriceQuote>> quotesUpTo(Collection<String> symbols, LocalDate upTo) {
        if (symbols.isEmpty()) {
            return Map.of();
        }
        return snapshots.findBySymbolInAndPriceDateLessThanEqual(symbols, upTo).stream()
                .collect(Collectors.groupingBy(PriceSnapshot::getSymbol,
                        Collectors.mapping(PriceSnapshot::toQuote, Collectors.toList())));
    }

    private static String normalize(String symbol) {
        return symbol.trim().toUpperCase(Locale.ROOT);
    }
}
