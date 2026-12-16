package com.novelrealm.module.sync.device;

import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.novelrealm.module.sync.exchange.SyncRequest;

/**
 * Where a batch stands among the member's syncs. Its request takes the lock of the member's syncs first, so that two
 * devices of one member apply one after the other and a pull never skips the rows of a sync not yet committed. A
 * device names the last batch the server acknowledged to it: a batch the server neither remembers nor holds as that
 * device's last means the server lost work it had acknowledged, as a restore from a backup does, and the device starts
 * over. A device offline longer than the server remembers batches, whose last answer was lost, starts over too: it
 * costs one full pull and loses nothing.
 */
@Service
public class SyncDeviceService {

    private final SyncDeviceRepository devices;

    SyncDeviceService(SyncDeviceRepository devices) {
        this.devices = devices;
    }

    /** Takes the lock of the member's syncs, and says whether the batch applies, applied already, or must not. */
    public SyncStart start(long userId, SyncRequest request) {
        long lastSeq = devices.lockState(userId);

        if (devices.batchKnown(userId, request.batchId())) {
            return new SyncStart(lastSeq, SyncStart.Mode.REPLAY);
        }

        UUID acknowledged = request.lastBatchId();
        boolean known = acknowledged == null
                || Objects.equals(devices.findLastBatchOf(userId, request.deviceId()).orElse(null), acknowledged)
                || devices.batchKnown(userId, acknowledged);

        return new SyncStart(lastSeq, known ? SyncStart.Mode.APPLY : SyncStart.Mode.RESET);
    }

    /** Records the batch as applied, the device's last acknowledged batch, and the last seq of the member's rows. */
    public void finish(long userId, SyncRequest request, long lastSeq) {
        devices.saveLastSeq(userId, lastSeq);
        devices.recordBatch(userId, request.deviceId(), request.batchId());
    }

    /**
     * Where a batch stands.
     *
     * @param lastSeq the last seq of the member's rows before the batch
     */
    public record SyncStart(long lastSeq, Mode mode) {

        /** What becomes of the batch. */
        public enum Mode {
            /** The batch is new: it applies. */
            APPLY,
            /** The batch applied already, its answer was lost: the server answers again without applying it. */
            REPLAY,
            /** The server lost what it had acknowledged to the device, which starts over: nothing applies. */
            RESET
        }
    }
}
