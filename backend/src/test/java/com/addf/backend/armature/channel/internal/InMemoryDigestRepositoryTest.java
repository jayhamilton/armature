package com.addf.backend.armature.channel.internal;

import com.addf.backend.armature.channel.DigestRepository;
import com.addf.backend.armature.channel.DigestRepositoryContract;

/** The in memory adapter passes the digest repository contract. */
class InMemoryDigestRepositoryTest extends DigestRepositoryContract {

    @Override
    protected DigestRepository newRepository() {
        return new InMemoryDigestRepository();
    }
}
