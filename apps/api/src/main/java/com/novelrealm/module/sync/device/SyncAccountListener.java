package com.novelrealm.module.sync.device;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.AccountDeletedEvent;

@Component
class SyncAccountListener {

    private final SyncDeviceRepository repository;

    SyncAccountListener(SyncDeviceRepository repository) {
        this.repository = repository;
    }

    @EventListener
    @Transactional
    void onAccountDeleted(AccountDeletedEvent event) {
        repository.eraseLibraryAndSync(event.userId());
    }
}
