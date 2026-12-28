package com.addf.backend.armature.demo;

import java.util.List;
import java.util.Map;

import com.addf.backend.armature.problem.ResourceNotFoundException;

/** Reading one item of a demo collection by id, as the real services would allow. */
final class DemoCollections {

    private DemoCollections() {
    }

    static Map<String, Object> byId(List<Map<String, Object>> items, String id, String kind) {
        return items.stream().filter(item -> id.equals(item.get("id"))).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(kind, id));
    }
}
