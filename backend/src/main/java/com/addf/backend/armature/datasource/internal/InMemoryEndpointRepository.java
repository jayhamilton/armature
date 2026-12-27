package com.addf.backend.armature.datasource.internal;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.addf.backend.armature.datasource.EndpointRepository;
import com.addf.backend.armature.datasource.SavedEndpoint;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/** Endpoints and their credentials in memory, the zero setup default: gone when the server stops. */
@SecondaryAdapter
@Repository
@Profile("!postgres")
class InMemoryEndpointRepository implements EndpointRepository {

    private record Kept(SavedEndpoint endpoint, String credential) {
        @Override
        public String toString() {
            return "Kept[" + endpoint + "]";
        }
    }

    private final Map<String, Kept> endpoints = new ConcurrentHashMap<>();

    @Override
    public Optional<SavedEndpoint> findById(String id) {
        return Optional.ofNullable(endpoints.get(id)).map(Kept::endpoint);
    }

    @Override
    public List<SavedEndpoint> findByOrganization(String organizationId) {
        return endpoints.values().stream().map(Kept::endpoint)
                .filter(endpoint -> endpoint.organizationId().equals(organizationId)).toList();
    }

    @Override
    public Optional<String> credential(String id) {
        return Optional.ofNullable(endpoints.get(id)).map(Kept::credential);
    }

    @Override
    public SavedEndpoint save(SavedEndpoint endpoint, String credential) {
        endpoints.put(endpoint.id(), new Kept(endpoint, credential));
        return endpoint;
    }

    @Override
    public void deleteById(String id) {
        endpoints.remove(id);
    }
}
