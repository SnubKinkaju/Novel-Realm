package com.novelrealm.module.notification.device;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Forgets every night the devices that have not opened the app for months. */
@Component
class PushDeviceJob {

    private static final Logger log = LoggerFactory.getLogger(PushDeviceJob.class);

    private final PushDeviceService deviceService;

    PushDeviceJob(PushDeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @Scheduled(cron = "0 40 4 * * *")
    void forgetUnseenDevices() {
        int forgotten = deviceService.forgetUnseen();

        if (forgotten > 0) {
            log.info("Forgot {} push devices unseen for {} days", forgotten, PushDeviceService.FORGOTTEN_AFTER.toDays());
        }
    }
}
