package com.novelrealm.module.passage.quotecard;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface QuoteCardRepository extends JpaRepository<QuoteCardEntity, Long> {

    List<QuoteCardEntity> findAllByQuoteIdIn(Collection<Long> quoteIds);
}
