package com.addf.backend.armature.capability;

import com.addf.backend.armature.capability.internal.InMemoryCapabilityRepository;

/** The in memory adapter passes the capability repository contract. */
class InMemoryCapabilityRepositoryTest extends CapabilityRepositoryContract {

    @Override
    protected CapabilityRepository newRepository() {
        return new InMemoryCapabilityRepository();
    }
}
