package com.manuelleoni.portfolio.price;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PriceSnapshotRepository extends JpaRepository<PriceSnapshot, UUID> {

    Optional<PriceSnapshot> findBySymbolAndPriceDate(String symbol, LocalDate priceDate);

    List<PriceSnapshot> findBySymbolOrderByPriceDateDesc(String symbol);

    /** The most recent snapshot of each of the given symbols; symbols never priced are absent. */
    @Query("""
            select p from PriceSnapshot p
            where p.symbol in :symbols
              and p.priceDate = (select max(q.priceDate) from PriceSnapshot q where q.symbol = p.symbol)
            """)
    List<PriceSnapshot> findLatestBySymbolIn(@Param("symbols") Collection<String> symbols);
}
