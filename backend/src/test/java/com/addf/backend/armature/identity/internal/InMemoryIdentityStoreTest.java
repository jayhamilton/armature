package com.addf.backend.armature.identity.internal;

class InMemoryIdentityStoreTest extends IdentityStoreContract {

    @Override
    protected IdentityStore newStore() {
        return new InMemoryIdentityStore();
    }
}
