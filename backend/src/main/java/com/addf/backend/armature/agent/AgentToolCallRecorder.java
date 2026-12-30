package com.addf.backend.armature.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import com.addf.backend.armature.agent.agui.AgUiEvent;
import com.addf.backend.armature.agent.agui.ToolCallArgs;
import com.addf.backend.armature.agent.agui.ToolCallEnd;
import com.addf.backend.armature.agent.agui.ToolCallStart;
import com.addf.backend.armature.help.HelpPassage;

/**
 * What {@link AgentTools} did during one chat turn: the tool calls, streamed as AG-UI
 * {@code TOOL_CALL_*} events the moment each runs, and the UI parts the panel shows afterwards.
 *
 * <p>A plain object, made fresh for each turn by {@link AgentService} and handed to the tools through
 * Spring AI's {@code ToolContext}: tools can run on a Reactor thread with no servlet request, where a
 * request scoped bean would fail. One proposal per message: {@link #composedThisTurn()} lets
 * {@code compose_board} refuse a second, while reading tools may be called as often as the model needs.
 */
public class AgentToolCallRecorder {

    private final List<ToolCall> toolCalls = new ArrayList<>();
    private final List<AgentUiPart> parts = new ArrayList<>();
    private final List<HelpPassage> help = new ArrayList<>();
    private final AtomicInteger partIdSequence = new AtomicInteger(1);
    private final AtomicInteger toolCallIdSequence = new AtomicInteger(1);
    private volatile Consumer<AgUiEvent> eventSink = event -> { };

    public void setEventSink(Consumer<AgUiEvent> eventSink) {
        this.eventSink = eventSink != null ? eventSink : event -> { };
    }

    /** Whether {@code compose_board} already made a proposal this turn. */
    public synchronized boolean composedThisTurn() {
        return toolCalls.stream().anyMatch(call -> call.name().equals("compose_board"));
    }

    /** Records a tool call, and the part the panel shows for it if any, and streams its events. */
    public synchronized void record(ToolCall toolCall, AgentUiPart part) {
        toolCalls.add(toolCall);
        if (part != null) {
            parts.add(part);
        }
        String toolCallId = "call-" + toolCallIdSequence.getAndIncrement();
        eventSink.accept(new ToolCallStart(toolCallId, toolCall.name()));
        eventSink.accept(new ToolCallArgs(toolCallId, toolCall.arguments()));
        eventSink.accept(new ToolCallEnd(toolCallId));
    }

    public int nextPartId() {
        return partIdSequence.getAndIncrement();
    }

    public synchronized List<ToolCall> toolCalls() {
        return List.copyOf(toolCalls);
    }

    /** Help sections the turn was given, by the prompt or by {@code search_help}: what the Sources card may list. */
    public synchronized void offerHelp(List<HelpPassage> passages) {
        help.addAll(passages);
    }

    public synchronized List<HelpPassage> offeredHelp() {
        return List.copyOf(help);
    }

    public synchronized List<AgentUiPart> parts() {
        return List.copyOf(parts);
    }
}
