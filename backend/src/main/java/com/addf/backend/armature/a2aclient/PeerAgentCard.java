package com.addf.backend.armature.a2aclient;

import java.util.List;

/**
 * What a peer agent's card says, as far as Armature uses it.
 *
 * @param url the JSON-RPC address requests go to
 * @param skills the ids of the skills it offers
 */
public record PeerAgentCard(String name, String description, String version, String url, List<String> skills) {

    public PeerAgentCard {
        skills = List.copyOf(skills);
    }
}
