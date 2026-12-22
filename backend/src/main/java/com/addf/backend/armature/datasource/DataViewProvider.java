package com.addf.backend.armature.datasource;

import java.util.List;

/**
 * Something that contributes {@link DataView}s: today the demo services, and in INC-06 the capabilities
 * whose manifests declare them. Declaring a bean that implements it is all it takes.
 */
public interface DataViewProvider {

    List<DataView> dataViews();
}
