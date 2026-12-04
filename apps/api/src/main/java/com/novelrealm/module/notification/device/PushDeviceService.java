package com.novelrealm.module.notification.device;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.notification.bell.NotificationType;

/**
 * The devices of the users. A token names one installation of the app: registering it from another account moves it
 * to that account, so that a phone shared by two accounts rings for the one signed in.
 */
@Service
public class PushDeviceService {

    /** A device unseen this long has been uninstalled, or has not opened the app for months: it is forgotten. */
    static final Duration FORGOTTEN_AFTER = Duration.ofDays(60);

    private final PushDeviceRepository deviceRepository;
    private final UserDirectoryService userDirectory;

    PushDeviceService(PushDeviceRepository deviceRepository, UserDirectoryService userDirectory) {
        this.deviceRepository = deviceRepository;
        this.userDirectory = userDirectory;
    }

    @Transactional
    void register(String email, PushDeviceRequest request) {
        Long userId = userDirectory.requireIdByEmail(email);
        Instant now = Instant.now();
        PushDeviceEntity device = deviceRepository.findByToken(request.token())
                .orElseGet(() -> new PushDeviceEntity(request.token(), now));

        device.update(userId, request, now);
        deviceRepository.save(device);
    }

    /** Only a device of the account: another account cannot silence a device it does not own. */
    @Transactional
    void remove(String email, String token) {
        deviceRepository.deleteByTokenAndUserId(token, userDirectory.requireIdByEmail(email));
    }

    /** The tokens of the devices of the user that show a notification of this type. */
    @Transactional(readOnly = true)
    public List<String> tokensShowing(Long userId, NotificationType type) {
        return deviceRepository.findByUserId(userId).stream()
                .filter(device -> device.shows(type))
                .map(PushDeviceEntity::getToken)
                .toList();
    }

    /** A token that FCM no longer knows: the app was uninstalled, or its data cleared. */
    @Transactional
    public void forget(String token) {
        deviceRepository.deleteByToken(token);
    }

    @Transactional
    int forgetUnseen() {
        return deviceRepository.deleteUnseenSince(Instant.now().minus(FORGOTTEN_AFTER));
    }
}
