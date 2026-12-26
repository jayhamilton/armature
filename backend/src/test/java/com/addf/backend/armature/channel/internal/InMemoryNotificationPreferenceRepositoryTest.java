package com.addf.backend.armature.channel.internal;

import com.addf.backend.armature.channel.NotificationPreferenceRepository;
import com.addf.backend.armature.channel.NotificationPreferenceRepositoryContract;

/** The in memory adapter passes the notification preference repository contract. */
class InMemoryNotificationPreferenceRepositoryTest extends NotificationPreferenceRepositoryContract {

    @Override
    protected NotificationPreferenceRepository newRepository() {
        return new InMemoryNotificationPreferenceRepository();
    }
}
