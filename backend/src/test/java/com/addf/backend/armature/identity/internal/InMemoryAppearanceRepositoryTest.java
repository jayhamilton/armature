package com.addf.backend.armature.identity.internal;

import com.addf.backend.armature.identity.AppearanceRepository;
import com.addf.backend.armature.identity.AppearanceRepositoryContract;

/** The in memory adapter passes the appearance repository contract. */
class InMemoryAppearanceRepositoryTest extends AppearanceRepositoryContract {

    @Override
    protected AppearanceRepository newRepository() {
        return new InMemoryAppearanceRepository();
    }
}
