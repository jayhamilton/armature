package com.addf.backend.armature.datasource;

import java.util.List;
import java.util.Map;

import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;

/** {@code data-source-unavailable}: the source did not answer, or did not answer with JSON. */
public class DataSourceUnavailableException extends ProblemException {

    public DataSourceUnavailableException(String reason) {
        this(reason, Map.of());
    }

    private DataSourceUnavailableException(String reason, Map<String, String> links) {
        super(ProblemType.DATA_SOURCE_UNAVAILABLE, reason, List.of(), links);
    }

    /** The same problem, with the gadget and its data link to retry. */
    DataSourceUnavailableException forGadget(String gadgetHref) {
        return new DataSourceUnavailableException(detail(), Map.of("gadgetInstance", gadgetHref, "retry",
                gadgetHref + "/data"));
    }
}
