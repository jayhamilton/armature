package com.addf.backend.armature.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.SignedInClients;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Which skill a request gets, and how the prompt carries it (SPEC-INC-13, 13c). No model is asked. */
class AssistantSkillsTest extends ApiTest {

    @Autowired
    AgentService agent;

    @Autowired
    ActorResolver actors;

    @Test
    void aRequestGetsTheOneSkillWithTheMostOfItsWords() {
        AssistantSkill slowdown = new AssistantSkill("slowdown", "Hosting", List.of("Slowdown", "down"), "Look.");
        AssistantSkill bill = new AssistantSkill("bill", "Billing", List.of("bill", "down", "charge"), "Add up.");
        AssistantSkills skills = new AssistantSkills(List.of(() -> List.of(slowdown), () -> List.of(bill)));

        assertThat(skills.forRequest("Is there a SLOWDOWN?")).contains(slowdown);
        assertThat(skills.forRequest("Break down the charge on my bill")).contains(bill);
        assertThat(skills.forRequest("Is it down?")).as("a tie goes by name, so it is always the same").contains(bill);
        assertThat(skills.forRequest("Download the slowdowns")).as("whole words only").isEmpty();
        assertThat(skills.forRequest("Add a pie chart")).isEmpty();
        assertThat(skills.forRequest(null)).isEmpty();
    }

    @Test
    void thePromptCarriesTheHostingSkillOnlyWhenItIsCalledForAndSomeoneIsSignedIn() {
        Actor alice = actors.resolve(signedIn.userId(SignedInClients.ALICE), Map.of()).orElseThrow();
        assertThat(prompt("The site is slow.", alice)).contains("Steps for this request, from Hosting (skill investigate-slowdown)",
                "engineer-availability", "do not allow").doesNotContain("description: Finds out");
        assertThat(prompt("Add a pie chart.", alice)).doesNotContain("Steps for this request");
        assertThat(prompt("The site is slow.", null)).doesNotContain("Steps for this request");
    }

    private String prompt(String message, Actor actor) {
        return agent.systemPrompt(new AgentRequest(message, null, null, null, null), actor, List.of(),
                agent.skill(message, actor));
    }
}
