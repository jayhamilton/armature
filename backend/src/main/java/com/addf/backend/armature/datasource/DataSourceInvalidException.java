package com.addf.backend.armature.datasource;

import java.util.List;
import java.util.Map;

import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;

/**
 * {@code data-source-invalid}: the gadget's data source cannot be used as configured. The pointer is
 * relative to the data source object (for example {@code /endpoint/id}).
 */
public class DataSourceInvalidException extends ProblemException {

    public DataSourceInvalidException(String reason, String pointer) {
        this(reason, pointer, Map.of());
    }

    private DataSourceInvalidException(String reason, String pointer, Map<String, String> links) {
        super(ProblemType.DATA_SOURCE_INVALID, "The data source cannot be used: " + reason,
                List.of(new FieldProblem("/properties/dataSource" + pointer, reason)), links);
    }

    /** The same problem, with the gadget to fix as a remediation link. */
    DataSourceInvalidException forGadget(String gadgetHref) {
        return new DataSourceInvalidException(errors().getFirst().detail(),
                errors().getFirst().pointer().substring("/properties/dataSource".length()),
                Map.of("gadgetInstance", gadgetHref));
    }
}
