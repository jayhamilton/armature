package com.addf.backend.armature.identity.internal;

class InMemoryRoleAssignmentStoreTest extends RoleAssignmentStoreContract {

    @Override
    protected Stores newStores() {
        InMemoryIdentityStore users = new InMemoryIdentityStore();
        return new Stores(users, new InMemoryRoleAssignmentStore(users));
    }
}
