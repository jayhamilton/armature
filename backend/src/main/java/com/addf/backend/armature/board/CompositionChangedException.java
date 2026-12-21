package com.addf.backend.armature.board;

import java.util.List;
import java.util.Map;

import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;

/**
 * Two transitions of one composition raced and this one lost: by the time it is answered the
 * composition is in another state, so it is reported as {@code transition-not-allowed} with the
 * composition to read again (SPEC-INC-03, decision 11).
 */
public class CompositionChangedException extends ProblemException {

    public CompositionChangedException(String compositionId) {
        super(ProblemType.TRANSITION_NOT_ALLOWED, "Composition '" + compositionId
                + "' changed while this request was made; read it again to see its state.", List.of(),
                Map.of("current", BoardCompositionRepresentations.href(compositionId)));
    }
}
