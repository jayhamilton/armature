package com.addf.backend.armature.datasource.internal;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.addf.backend.armature.datasource.Dataset;
import com.addf.backend.armature.datasource.DatasetRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/** Datasets in memory, the zero setup default. */
@SecondaryAdapter
@Repository
@Profile("!postgres")
class InMemoryDatasetRepository implements DatasetRepository {

    private final Map<String, Dataset> datasets = new ConcurrentHashMap<>();

    @Override
    public Optional<Dataset> findById(String id) {
        return Optional.ofNullable(datasets.get(id));
    }

    @Override
    public List<Dataset> findByOrganization(String organizationId) {
        return datasets.values().stream().filter(dataset -> dataset.organizationId().equals(organizationId))
                .sorted(Comparator.comparing((Dataset dataset) -> dataset.definition().name(),
                        String.CASE_INSENSITIVE_ORDER).thenComparing(Dataset::id))
                .toList();
    }

    @Override
    public Dataset save(Dataset dataset) {
        datasets.put(dataset.id(), dataset);
        return dataset;
    }

    @Override
    public void deleteById(String id) {
        datasets.remove(id);
    }
}
