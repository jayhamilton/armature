package com.addf.backend.armature.agent;

import java.util.List;

/**
 * Something that adds gadget types to the {@link GadgetLibrary} (SPEC-INC-06, decision 6): today the
 * capabilities. Read on every lookup, so a type appears and goes as its contributor does. The agent module
 * owns this port, so it never depends on who implements it.
 */
public interface GadgetTypeProvider {

    List<GadgetTypeContribution> gadgetTypes();
}
