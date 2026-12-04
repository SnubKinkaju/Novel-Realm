package com.novelrealm.module.notification.device;

import jakarta.validation.constraints.NotBlank;

/** A device that stops receiving the notifications of the account, when the user signs out. */
record PushDeviceRemovalRequest(@NotBlank(message = "Le jeton de l'appareil est obligatoire") String token) {
}
