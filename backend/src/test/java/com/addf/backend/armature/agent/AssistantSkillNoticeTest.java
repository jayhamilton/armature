package com.addf.backend.armature.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.agent.agui.CustomEvent;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.SignedInClients;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

/** The person is told when a capability's steps were given for a reply, and by whom (SPEC-INC-13, 13c). */
@Import(AssistantSkillNoticeTest.Scripted.class)
class AssistantSkillNoticeTest extends ApiTest {

    @Autowired
    AgentService agent;

    @Autowired
    ActorResolver actors;

    @Test
    void aReplyASkillWasGivenForSaysWhoGaveIt() throws Exception {
        assertThat(notices("Our site is slow.")).containsExactly(
                "The assistant was given steps by Hosting for this answer (investigate-slowdown).");
        assertThat(notices("Hello!")).isEmpty();
    }

    private List<String> notices(String message) throws InterruptedException {
        Actor alice = actors.resolve(signedIn.userId(SignedInClients.ALICE), Map.of()).orElseThrow();
        List<Object> events = new CopyOnWriteArrayList<>();
        CountDownLatch done = new CountDownLatch(1);
        agent.chatStream(new AgentRequest(message, null, null, null, null), alice, new SseEmitter(0L) {
            @Override
            public void send(SseEmitter.SseEventBuilder event) {
                event.build().stream().map(ResponseBodyEmitter.DataWithMediaType::getData).forEach(events::add);
            }

            @Override
            public synchronized void complete() {
                done.countDown();
            }
        });
        assertThat(done.await(10, TimeUnit.SECONDS)).isTrue();
        return events.stream().filter(CustomEvent.class::isInstance).map(event -> (AgentUiPart) ((CustomEvent) event).value())
                .map(AgentUiPart::text).toList();
    }

    @TestConfiguration
    static class Scripted {

        /** Answers every turn with one word, so no model is needed. */
        @Bean
        @Primary
        ChatModel oneWordModel() {
            return new ChatModel() {
                @Override
                public ChatResponse call(Prompt prompt) {
                    return new ChatResponse(List.of(new Generation(new AssistantMessage("Yes."))));
                }

                @Override
                public Flux<ChatResponse> stream(Prompt prompt) {
                    return Flux.just(call(prompt));
                }
            };
        }
    }
}
