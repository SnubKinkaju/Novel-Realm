package com.novelrealm.module.sync.batch;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.sync.change.SyncChangedEvent;
import com.novelrealm.module.sync.device.SyncDeviceService;
import com.novelrealm.module.sync.device.SyncDeviceService.SyncStart;
import com.novelrealm.module.sync.exchange.SyncRequest;
import com.novelrealm.module.sync.exchange.SyncResponse;
import com.novelrealm.module.sync.failure.SyncErrorKind;
import com.novelrealm.module.sync.merge.SyncMergeService.Scope;
import com.novelrealm.module.sync.pull.SyncAnswerService;
import com.novelrealm.module.sync.pull.SyncAnswerService.AnswerContext;
import com.novelrealm.module.sync.pull.SyncCursorId;
import com.novelrealm.module.sync.pull.SyncPageService.Seqs;
import com.novelrealm.module.sync.validation.SyncValidator;
import com.novelrealm.module.sync.validation.SyncValidator.Validation;
import com.novelrealm.platform.web.ApiException;

/**
 * One batch of the sync, in one transaction: its checks, the lock of the member's syncs, its apply, the record of the
 * batch, and its answer. A batch the server applied already applies no second time, which keeps a reading time from
 * being added twice, and answers again the refusals of its quotas; a device the server cannot follow, after a restore
 * or with a cursor the server did not write, applies nothing and starts over with no last batch.
 */
@Service
class SyncService {

    private final UserDirectoryService users;
    private final SyncDeviceService devices;
    private final SyncValidator validator;
    private final SyncApplyService applier;
    private final SyncReplayService replays;
    private final SyncAnswerService answers;
    private final ApplicationEventPublisher events;

    SyncService(UserDirectoryService users, SyncDeviceService devices, SyncValidator validator,
            SyncApplyService applier, SyncReplayService replays, SyncAnswerService answers,
            ApplicationEventPublisher events) {
        this.users = users;
        this.devices = devices;
        this.validator = validator;
        this.applier = applier;
        this.replays = replays;
        this.answers = answers;
        this.events = events;
    }

    /**
     * @throws ApiException {@code SYNC_ACCOUNT_MISMATCH} when the batch was built for another account than the
     *     signed-in one, {@code SYNC_BATCH_TOO_LARGE} when its novels hold more chapters than a batch may
     */
    @Transactional
    SyncResponse sync(String email, SyncRequest request) {
        long userId = users.requireIdByEmail(email);

        if (userId != request.accountId()) {
            throw new ApiException(SyncErrorKind.SYNC_ACCOUNT_MISMATCH);
        }

        if (request.chapterCount() > SyncRequest.MAX_CHAPTERS) {
            throw new ApiException(SyncErrorKind.SYNC_BATCH_TOO_LARGE, Map.of("max", SyncRequest.MAX_CHAPTERS));
        }

        users.lockWriter(userId);
        long serverNow = Instant.now().toEpochMilli();
        SyncStart start = devices.start(userId, request);
        Optional<SyncCursorId> cursor = answers.cursorOf(request, start.lastSeq());

        if (start.mode() == SyncStart.Mode.RESET || cursor.isEmpty()) {
            return answers.reset(request, start.lastSeq(), serverNow);
        }

        Validation validation = validator.validate(request, serverNow);
        Seqs seqs = start.mode() == SyncStart.Mode.APPLY
                ? applied(userId, request, validation, start)
                : replayed(userId, validation, start);
        AnswerContext context = new AnswerContext(seqs, serverNow, validation.findings());

        return answers.answer(userId, validation.batch(), cursor.get(), context);
    }

    /** Applies a new batch, records it, and answers the last seq of the member's rows before and after it. */
    private Seqs applied(long userId, SyncRequest request, Validation validation, SyncStart start) {
        Scope scope = new Scope(userId, request.deviceId(), start.lastSeq());
        applier.apply(scope, validation, validation.serverNow());
        devices.finish(userId, request, scope.lastSeq());

        if (scope.lastSeq() > start.lastSeq()) {
            events.publishEvent(new SyncChangedEvent(userId, request.deviceId()));
        }

        return new Seqs(start.lastSeq(), scope.lastSeq(), scope.changedUnnamedRows());
    }

    /** Answers again the refusals of a batch the server applied already, which changes nothing. */
    private Seqs replayed(long userId, Validation validation, SyncStart start) {
        replays.refuseAgain(userId, validation.batch(), validation.findings());

        return new Seqs(start.lastSeq(), start.lastSeq(), false);
    }
}
