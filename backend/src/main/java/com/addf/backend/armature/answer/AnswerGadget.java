package com.addf.backend.armature.answer;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The gadget an answer shows its data in: a gadget type the hosts know, a title, and the gadget's
 * properties, with the data source and its query in {@code properties.dataSource} (SPEC-INC-04,
 * decision 2). Pinning an answer puts exactly this gadget on a board.
 */
public record AnswerGadget(String type, String title, Map<String, Object> properties) {

    public AnswerGadget {
        properties = properties == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(properties));
    }

    /** The data source the answer was read from, as the gadget stores it. */
    public Object dataSource() {
        return properties.get("dataSource");
    }
}
