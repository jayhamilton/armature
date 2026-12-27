package com.addf.backend.armature.datasource;

import java.util.List;

/**
 * Something that contributes {@link DataView}s: the capabilities whose manifests declare them, and an organization's
 * datasets. Declaring a bean that implements it is all it takes.
 */
public interface DataViewProvider {

    /** The views everybody has. */
    List<DataView> dataViews();

    /** The views the members of an organization have: everybody's, unless it has some of its own. */
    default List<DataView> dataViews(String organizationId) {
        return dataViews();
    }
}
