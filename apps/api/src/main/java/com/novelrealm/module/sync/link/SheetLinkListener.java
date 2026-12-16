package com.novelrealm.module.sync.link;

import java.util.List;
import java.util.Map;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.sheet.SheetStoredEvent;

/**
 * Links the members' own rows to what a sheet report stored, in the report's transaction: the novels at the address of
 * an edition it created, and the chapters at the addresses of the chapters it added, which a sync applied before the
 * catalogue held them. A row a sync applies afterwards finds its ids at that time. A linked row takes the next seq of
 * its member, under the lock of the member's syncs, so that the member's other devices pull its ids; the members are
 * locked in the order of their ids, as no two reports then wait on each other.
 */
@Component
class SheetLinkListener {

    private final MemberLinkRepository links;

    SheetLinkListener(MemberLinkRepository links) {
        this.links = links;
    }

    @EventListener
    @Transactional
    void onSheetStored(SheetStoredEvent sheet) {
        if (sheet.created()) {
            links.linkNovels(sheet.editionId(), sheet.source(), sheet.address());
        }

        List<Map.Entry<String, Long>> added = List.copyOf(sheet.addedChapters().entrySet());

        if (!added.isEmpty()) {
            links.linkChapters(added.stream().map(Map.Entry::getKey).toArray(String[]::new),
                    added.stream().map(Map.Entry::getValue).toArray(Long[]::new), sheet.editionId());
        }
    }
}
