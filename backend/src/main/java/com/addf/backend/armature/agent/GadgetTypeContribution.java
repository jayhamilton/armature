package com.addf.backend.armature.agent;

import java.util.List;
import java.util.Map;

/**
 * A gadget type something other than {@code library.json} adds (SPEC-INC-06, 06b): a built in type
 * ({@code baseType}) with its own name, words, and defaults, drawn by the base type's element in every host.
 *
 * @param type the contributed name, such as {@code ConnectionHealthGadget}
 * @param baseType the built in {@code componentType} that draws it, such as {@code StatisticComponent}
 * @param values property values a new gadget of this type starts with
 * @param dataSource the data source a new gadget of this type reads, as a gadget stores it; may be {@code null}
 * @param source who contributes it, such as a capability's id
 * @param helpTopic the help page for it, as a {@code section/slug} the help catalog serves
 */
public record GadgetTypeContribution(String type, String baseType, String title, String subtitle, String description,
        List<String> semanticTypes, String icon, Map<String, Object> values, Map<String, Object> dataSource,
        String source, String helpTopic) {
}
