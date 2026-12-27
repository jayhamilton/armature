/**
 * Data sources (INC-04): the {@link com.addf.backend.armature.datasource.DataSourceStrategy} port and
 * its {@link com.addf.backend.armature.datasource.DataSourceRegistry}, the built in strategies
 * ({@code StaticJsonSource}, {@code RestSource}), REST endpoint definitions (SPEC-73) and the hosts
 * they may be on (INC-14c), the {@code Dataset}s
 * people make from them (INC-14b), and a gadget's data at {@code /gadgetInstance/{id}/data}. Reading a
 * gadget's data checks its board through {@code BoardService}, as the person asking.
 */
@ApplicationModule(displayName = "Data source", allowedDependencies = { "board", "identity", "patterns", "problem",
        "tmf" })
package com.addf.backend.armature.datasource;

import org.springframework.modulith.ApplicationModule;
