package com.addf.backend.armature.identity;

import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

/**
 * How a person wants Armature to look (SPEC-INC-17): the theme they chose, which follows them to every browser and
 * device they sign in on.
 *
 * @param ownerId the person's id; one appearance per person
 * @param theme the chosen theme's id, one of {@link ThemeCatalog#ids()}
 */
@AggregateRoot
public record Appearance(@Identity String ownerId, String organizationId, String theme) {
}
