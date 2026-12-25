package com.addf.backend.armature.capability;

import java.util.List;

import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;

/** A manifest breaks the manifest's rules: {@code capability-manifest-invalid}, one field problem per rule broken. */
public class ManifestInvalidException extends ProblemException {

    public ManifestInvalidException(List<FieldProblem> errors) {
        super(ProblemType.CAPABILITY_MANIFEST_INVALID, describe(errors), errors);
    }

    private static String describe(List<FieldProblem> errors) {
        return errors.size() == 1
                ? "The manifest was not registered: " + errors.getFirst().pointer() + " " + errors.getFirst().detail()
                : "The manifest was not registered: " + errors.size() + " members are not valid; see errors.";
    }
}
