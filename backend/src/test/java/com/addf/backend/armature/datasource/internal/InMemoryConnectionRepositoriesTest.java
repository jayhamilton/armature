package com.addf.backend.armature.datasource.internal;

import com.addf.backend.armature.datasource.ConnectionRepositoriesContract;

/** The in memory adapters pass the same contract as the PostgreSQL ones. */
class InMemoryConnectionRepositoriesTest extends ConnectionRepositoriesContract {

    @Override
    protected Repositories newRepositories() {
        return new Repositories(new InMemoryEndpointRepository(), new InMemoryDatasetRepository(),
                new InMemoryApprovedHostRepository());
    }
}
