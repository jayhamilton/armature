package com.addf.backend.armature.hub.internal;

import com.addf.backend.armature.hub.HubSubscriptionRepository;
import com.addf.backend.armature.hub.HubSubscriptionRepositoryContract;

/** The in memory adapter passes the hub subscription repository contract. */
class InMemoryHubSubscriptionRepositoryTest extends HubSubscriptionRepositoryContract {

    @Override
    protected HubSubscriptionRepository newRepository() {
        return new InMemoryHubSubscriptionRepository();
    }
}
