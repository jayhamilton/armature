package com.addf.backend.armature.datasource;

/**
 * Asked before a data source is read (SPEC-INC-06, 06b): a guard may refuse the read with a problem, or do
 * what must happen first. The capability module's guard refuses a source whose capability contributes
 * nothing now, and activates an inactive one on its first use. The datasource module owns this port, so it
 * never depends on who implements it.
 */
public interface DataSourceGuard {

    /**
     * Lets the read go ahead by returning, or refuses it.
     *
     * @throws com.addf.backend.armature.problem.ProblemException to refuse, with the problem the reader gets
     */
    void check(DataSourceSpec spec);
}
