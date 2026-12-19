package com.novelrealm.module.catalog.merge;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.AccountDeletedEvent;

@Component
class CatalogAccountListener {

    private final WorkMergeRepository repository;

    CatalogAccountListener(WorkMergeRepository repository) {
        this.repository = repository;
    }

    @EventListener
    @Transactional
    void onAccountDeleted(AccountDeletedEvent event) {
        repository.clearAttribution(event.userId());
    }
}
