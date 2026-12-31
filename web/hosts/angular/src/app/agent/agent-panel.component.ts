import { ChangeDetectionStrategy, ChangeDetectorRef, Component, ElementRef, OnDestroy, ViewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatCardModule } from '@angular/material/card';
import { MatInputModule } from '@angular/material/input';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { from, interval, Observable, Subscription } from 'rxjs';
import { applyA2uiAction, parsePayload, resolveUiPart, startAssistantRun, type ResolvedPart } from '@armature/core';
import { AgentService, AgentUiPart, AgUiEvent } from './agent.service';
import { AgentActionService } from './agent-action.service';
import { EventService } from '../eventservice/event.service';
import { IGadget } from '../gadgets/common/gadget-common/gadget-base/gadget.model';
import { A2uiNode } from './a2ui/a2ui.model';
import { A2uiRendererComponent } from './a2ui/a2ui-renderer.component';
import { McpAppViewerComponent } from './mcp-app-viewer.component';
import { AnswerCardComponent } from './answer-card.component';
import { BoardCompositionCardComponent } from './board-composition-card.component';
import { AssistantReplyComponent } from './assistant-reply.component';
import { HelpSourcesCardComponent } from './help-sources-card.component';

type ChatPart = ResolvedPart<IGadget>;

interface ChatMessage {
  id: number;
  role: 'user' | 'assistant';
  content?: string;
  parts?: ChatPart[];
  toolCalls?: Array<{ name: string; arguments: string }>;
}

@Component({
  selector: 'app-agent-panel',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    MatCardModule,
    MatInputModule,
    MatButtonModule,
    MatIconModule,
    A2uiRendererComponent,
    McpAppViewerComponent,
    BoardCompositionCardComponent,
    AnswerCardComponent,
    AssistantReplyComponent,
    HelpSourcesCardComponent,
  ],
  template: `
    <div class="agent-panel">
      <div class="agent-panel__header">
        <div class="agent-panel__header-text">
          <span class="agent-panel__header-title">Assistant</span>
          <span class="agent-panel__header-subtitle">Ask about your boards in your own words</span>
        </div>
        <div class="agent-panel__header-actions">
          @if (voiceOutputSupported) {
            <button
              mat-icon-button
              class="agent-panel__header-btn"
              [class.agent-panel__voice-toggle--active]="readAloud"
              (click)="toggleReadAloud()"
              [attr.aria-pressed]="readAloud"
              [attr.aria-label]="readAloud ? 'Turn off reading replies aloud' : 'Read replies aloud'"
            >
              <mat-icon>{{ readAloud ? 'volume_up' : 'volume_off' }}</mat-icon>
            </button>
          }
          <button mat-icon-button class="agent-panel__header-btn agent-panel__close" (click)="close()" aria-label="Close assistant panel">
            <mat-icon>close</mat-icon>
          </button>
        </div>
      </div>

      <div class="agent-panel__body">
      <div class="agent-panel__conversation" #conversation (scroll)="onConversationScroll()">
        @if (messages.length === 0) {
          <!-- A welcome with a few things to try, each of which fills the box below (SPEC-INC-21, 21b). -->
          <div class="agent-panel__empty-state agent-welcome">
            <img class="agent-welcome__illustration" src="/assets/images/illustrations/search.svg" alt="" aria-hidden="true" />
            <p class="agent-welcome__title">What would you like to know?</p>
            <p>I can explain what a board shows, find what changed, or build a new board for you.</p>
            <div class="agent-welcome__ideas" role="group" aria-label="Things to ask">
              @for (idea of ideas; track idea) {
                <button type="button" class="agent-welcome__idea" (click)="prompt = idea">{{ idea }}</button>
              }
            </div>
          </div>
        }

        @for (message of messages; track message.id) {
          <div class="agent-panel__message" [class.agent-panel__message--assistant]="message.role === 'assistant'">
            <div class="agent-panel__message-role">{{ message.role === 'assistant' ? 'Assistant' : 'You' }}</div>
            <div class="agent-panel__message-content">
              @if (message.content) {
                @if (message.role === 'assistant') {
                  <app-assistant-reply [content]="message.content" [sources]="sourcesOf(message)"></app-assistant-reply>
                } @else {
                  <p>{{ message.content }}</p>
                }
              }

              @if (message.parts?.length) {
                @for (part of message.parts; track part.id) {
                  @if (part.type === 'text') {
                    <p>{{ part.text }}</p>
                  }

                  @if (part.type === 'component' && part.componentType === 'board-list') {
                    <div class="agent-panel__component-card">
                      <div class="agent-panel__component-label">Your boards</div>
                      @if (part.boardSummaries?.length) {
                        <ul class="agent-panel__board-list">
                          @for (board of part.boardSummaries; track board.id) {
                            <li>
                              <span>{{ board.title }}</span>
                              <button mat-button (click)="switchBoard(board.id)">Switch</button>
                            </li>
                          }
                        </ul>
                      } @else {
                        <p>No boards found yet.</p>
                      }
                    </div>
                  }

                  @if (part.type === 'component' && part.componentType === 'board-composition') {
                    <app-board-composition-card [href]="part.compositionHref" [applied]="part.compositionApplied"></app-board-composition-card>
                  }
                  @if (part.type === 'component' && part.componentType === 'answer') {
                    <app-answer-card [href]="part.answerHref"></app-answer-card>
                  }
                  @if (part.type === 'component' && part.componentType === 'help-sources') {
                    <app-help-sources-card [sources]="part.helpSources"></app-help-sources-card>
                  }

                  @if (part.type === 'component' && part.componentType === 'gadget-move') {
                    <div class="agent-panel__component-card">
                      <div class="agent-panel__component-label">Move gadget</div>
                      @if (part.gadgetMoveTarget) {
                        <div class="agent-panel__gadget-preview">
                          <mat-icon>{{ part.gadgetMoveTarget.icon }}</mat-icon>
                          <div>
                            <div class="agent-panel__gadget-title">{{ part.gadgetMoveTarget.title }}</div>
                            <div class="agent-panel__gadget-subtitle">Move {{ part.direction }}</div>
                          </div>
                        </div>
                        <span class="agent-panel__applied-badge">Moved {{ part.direction }} ✓</span>
                      } @else {
                        <p>Couldn't find a gadget matching "{{ part.gadgetMoveQuery }}" on this board.</p>
                      }
                    </div>
                  }

                  @if (part.type === 'component' && part.componentType === 'gadget-remove') {
                    <div class="agent-panel__component-card">
                      <div class="agent-panel__component-label">Remove gadget</div>
                      @if (part.gadgetRemoveTarget) {
                        <div class="agent-panel__gadget-preview">
                          <mat-icon>{{ part.gadgetRemoveTarget.icon }}</mat-icon>
                          <div>
                            <div class="agent-panel__gadget-title">{{ part.gadgetRemoveTarget.title }}</div>
                          </div>
                        </div>
                        <span class="agent-panel__applied-badge">Removed ✓</span>
                      } @else {
                        <p>Couldn't find a gadget matching "{{ part.gadgetRemoveQuery }}" on this board.</p>
                      }
                    </div>
                  }

                  @if (part.type === 'component' && part.componentType === 'row-add') {
                    <div class="agent-panel__component-card">
                      <div class="agent-panel__component-label">Add row</div>
                      <span class="agent-panel__applied-badge">Row added ✓</span>
                    </div>
                  }

                  @if (part.type === 'component' && part.componentType === 'row-layout') {
                    <div class="agent-panel__component-card">
                      <div class="agent-panel__component-label">Row layout</div>
                      @if (part.rowLayoutApplied) {
                        <span class="agent-panel__applied-badge">
                          Row {{ (part.rowIndex ?? 0) + 1 }} set to {{ part.rowStructure }} ✓
                        </span>
                      } @else {
                        <p>Couldn't find row {{ (part.rowIndex ?? 0) + 1 }} on this board.</p>
                      }
                    </div>
                  }

                  @if (part.type === 'component' && part.componentType === 'gadget-suggestion') {
                    <div class="agent-panel__component-card">
                      <div class="agent-panel__component-label">Suggested gadget</div>
                      @if (part.gadgetPreview) {
                        <div class="agent-panel__gadget-preview">
                          <mat-icon>{{ part.gadgetPreview.icon }}</mat-icon>
                          <div>
                            <div class="agent-panel__gadget-title">{{ part.gadgetPreview.title }}</div>
                            <div class="agent-panel__gadget-subtitle">{{ part.gadgetPreview.subtitle }}</div>
                          </div>
                        </div>
                        <span class="agent-panel__applied-badge">Added ✓</span>
                      } @else {
                        <p>This gadget type isn't in the library.</p>
                      }
                    </div>
                  }

                  @if (part.type === 'component' && part.componentType === 'a2ui-card') {
                    <div class="agent-panel__component-card">
                      <div class="agent-panel__component-label">Suggested gadget</div>
                      @if (part.gadgetPreview) {
                        <div class="agent-panel__gadget-preview">
                          <mat-icon>{{ part.gadgetPreview.icon }}</mat-icon>
                          <div>
                            <div class="agent-panel__gadget-title">{{ part.gadgetPreview.title }}</div>
                            <div class="agent-panel__gadget-subtitle">{{ part.gadgetPreview.subtitle }}</div>
                          </div>
                        </div>
                      } @else {
                        <p>This gadget type isn't in the library.</p>
                      }

                      @if (!part.a2uiResolution) {
                        <app-a2ui-renderer
                          [node]="a2uiNode(part)"
                          (action)="handleA2uiAction(part, $event)"
                        ></app-a2ui-renderer>
                      } @else if (part.a2uiResolution === 'confirmed') {
                        <span class="agent-panel__applied-badge">Added ✓</span>
                      } @else {
                        <span class="agent-panel__applied-badge">Dismissed</span>
                      }
                    </div>
                  }

                  @if (part.type === 'iframe') {
                    <div class="agent-panel__iframe-card">
                      <div class="agent-panel__component-label">{{ part.title }}</div>
                      <iframe [src]="part.src" title="{{ part.title }}"></iframe>
                    </div>
                  }

                  @if (part.type === 'mcp-app') {
                    @if (mcpAppToolName(part); as toolName) {
                      <app-mcp-app-viewer [toolName]="toolName"></app-mcp-app-viewer>
                    }
                  }
                }
              }

              @if (message.toolCalls?.length) {
                <div class="agent-panel__tools">
                  <div class="agent-panel__response-title">Tools</div>
                  <ul>
                    @for (tool of message.toolCalls; track tool.name) {
                      <li>{{ tool.name }} → {{ tool.arguments }}</li>
                    }
                  </ul>
                </div>
              }
            </div>
          </div>
        }

        @if (sending) {
          <div class="agent-panel__message agent-panel__message--assistant">
            <div class="agent-panel__message-role">Assistant</div>
            <div class="agent-panel__typing" role="status" [attr.aria-label]="thinking ? 'Assistant is thinking' : 'Assistant is working'">
              @if (thinking) {
                <span class="agent-panel__thinking-label">Thinking…</span>
              }
              @for (scale of typingDotScales; track $index) {
                <span class="agent-panel__typing-dot" [style.transform]="'scale(' + scale + ')'" [style.opacity]="scale"></span>
              }
            </div>
          </div>
        }
      </div>

      @if (newReplyAvailable) {
        <button class="agent-panel__jump-latest" mat-stroked-button (click)="jumpToLatest()">
          <mat-icon>arrow_downward</mat-icon> New reply
        </button>
      }

      <div class="agent-panel__composer">
        <mat-form-field appearance="outline" class="agent-panel__input">
          <mat-label>Ask the dashboard</mat-label>
          <textarea
            matInput
            rows="5"
            [(ngModel)]="prompt"
            [disabled]="sending"
            (keyup.enter)="send()"
          ></textarea>
        </mat-form-field>

        <div class="agent-panel__composer-actions">
          @if (voiceInputSupported) {
            <button
              mat-icon-button
              class="agent-panel__mic"
              [class.agent-panel__mic--active]="listening"
              [disabled]="sending"
              (click)="toggleListening()"
              [attr.aria-pressed]="listening"
              [attr.aria-label]="listening ? 'Stop voice input' : 'Start voice input'"
            >
              <mat-icon>{{ listening ? 'mic' : 'mic_none' }}</mat-icon>
            </button>
          }

          <button
            mat-icon-button
            class="agent-panel__send"
            [disabled]="sending"
            (click)="send()"
            aria-label="Send message"
          >
            <mat-icon>send</mat-icon>
          </button>
        </div>
      </div>
      </div>
    </div>
  `,
  styles: [
    `:host { display: block; height: 100%; box-sizing: border-box; }`,
    // Header now matches the flush, colored title bar every other side panel
    // uses (library/help/config-panel-header): full-width, --app-panel-header
    // background, no host-level inset around it. The rest of the panel's
    // content keeps that 16px inset via .agent-panel__body's own padding
    // instead of relying on :host padding, which used to apply uniformly
    // (including around the header, which is why it never looked like the
    // other panels' flush bars).
    `.agent-panel { display: flex; flex-direction: column; height: 100%; }`,
    `.agent-panel__header { display: flex; align-items: center; justify-content: space-between; padding: 12px 16px; background-color: var(--app-surface); border-bottom: 1px solid var(--app-border); color: var(--app-text); flex-shrink: 0; gap: 8px; }`,
    `.agent-panel__header-text { display: flex; flex-direction: column; min-width: 0; }`,
    `.agent-panel__header-title { font-size: 1rem; font-weight: 500; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }`,
    `.agent-panel__header-subtitle { font-size: 0.75rem; opacity: 0.8; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }`,
    `.agent-panel__header-actions { display: flex; align-items: center; flex-shrink: 0; }`,
    `.agent-panel__header-btn { color: var(--app-text-secondary); flex-shrink: 0; }`,
    `.agent-panel__voice-toggle--active { background-color: var(--app-brand-tint-strong); }`,
    `.agent-panel__body { flex: 1; display: flex; flex-direction: column; gap: 12px; padding: 12px 16px 16px; min-height: 0; }`,
    `.agent-panel__conversation { flex: 1; display: flex; flex-direction: column; gap: 12px; overflow: auto; padding-right: 4px; }`,
    `.agent-panel__composer { display: flex; flex-direction: column; gap: 8px; }`,
    `.agent-panel__input { width: 100%; }`,
    // What the person said is set apart; the assistant's words stand on the panel itself, and only cards have a frame.
    `.agent-panel__message { padding: 10px 14px; border-radius: 10px; background: var(--app-surface-quiet); animation: agent-panel-arrive 0.3s ease-out; }`,
    `.agent-panel__message--assistant { padding: 4px 0; border-radius: 0; background: none; }`,
    `.agent-panel__message-role { margin-bottom: 2px; font-size: 13px; color: var(--app-text-secondary); }`,
    `@keyframes agent-panel-arrive { from { opacity: 0; transform: translateY(4px); } }`,
    `@media (prefers-reduced-motion: reduce) { .agent-panel__message { animation: none; } }`,
    `.agent-panel__message-content p { margin: 0; white-space: pre-wrap; }`,
    `.agent-panel__response-title { font-weight: 600; margin-bottom: 6px; }`,
    `.agent-panel__tools { margin-top: 8px; }`,
    `.agent-panel__component-card, .agent-panel__iframe-card { margin-top: 8px; border: 1px solid var(--app-border); border-radius: 8px; padding: 10px; background: var(--app-background); }`,
    `.agent-panel__component-label { font-size: 0.8rem; font-weight: 600; color: var(--app-text-secondary); margin-bottom: 6px; }`,
    `.agent-panel__gadget-preview { display: flex; align-items: center; gap: 10px; margin-bottom: 10px; }`,
    `.agent-panel__gadget-title { font-weight: 600; }`,
    `.agent-panel__gadget-subtitle { color: var(--app-text-secondary); font-size: 0.85rem; }`,
    `.agent-panel__applied-badge { color: var(--app-text-secondary); font-size: 0.85rem; font-weight: 600; }`,
    `.agent-panel__board-list { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 6px; }`,
    `.agent-panel__board-list li { display: flex; align-items: center; justify-content: space-between; gap: 8px; }`,
    `.agent-panel__iframe-card iframe { width: 100%; min-height: 220px; border: 0; border-radius: 8px; background: white; }`,
    `.agent-panel__empty-state p { margin: 0; color: var(--app-text-secondary); }`,
    `.agent-welcome { display: flex; flex-direction: column; align-items: flex-start; gap: 8px; padding: 16px 4px 8px; }`,
    `.agent-welcome__illustration { width: 160px; height: 110px; object-fit: contain; margin-bottom: 8px; }`,
    `.agent-panel__empty-state p.agent-welcome__title { color: var(--app-text); font-family: var(--app-font-headline, inherit); font-size: 20px; font-weight: 600; }`,
    `.agent-welcome__ideas { display: flex; flex-direction: column; gap: 8px; width: 100%; margin-top: 8px; }`,
    `.agent-welcome__idea { font: inherit; font-size: 14px; text-align: left; color: var(--app-text); background: var(--app-surface-quiet); border: 1px solid var(--app-border); border-radius: 12px; padding: 10px 14px; cursor: pointer; }`,
    `.agent-welcome__idea:hover { border-color: var(--app-brand); background: var(--app-brand-tint); }`,
    `.agent-welcome__idea:focus-visible { outline: 2px solid var(--app-brand); outline-offset: 2px; }`,
    `.agent-panel__typing { display: flex; gap: 6px; align-items: center; height: 20px; }`,
    `.agent-panel__thinking-label { font-size: 0.8rem; color: var(--app-text-secondary); }`,
    // Scale/opacity are randomized in the component on an interval rather than
    // via a repeating @keyframes loop, so the motion doesn't visibly cycle -
    // the transition here just smooths each jump into the next one.
    `.agent-panel__typing-dot { width: 6px; height: 6px; border-radius: 50%; background: var(--app-text-secondary); transition: transform 260ms ease, opacity 260ms ease; }`,
    `.agent-panel__jump-latest { align-self: center; font-size: 0.85rem; }`,
    `.agent-panel__composer-actions { display: flex; gap: 8px; align-self: flex-end; }`,
    `.agent-panel__send { width: 44px; height: 44px; min-width: 44px; min-height: 44px; padding: 0; border-radius: 50%; background: var(--app-brand); color: var(--app-brand-contrast); display: inline-flex; align-items: center; justify-content: center; line-height: 1; }`,
    `.agent-panel__send:hover { background: var(--app-brand-tint-strong); color: var(--app-brand-ink); }`,
    `.agent-panel__send mat-icon { display: flex; align-items: center; justify-content: center; font-size: 20px; width: 20px; height: 20px; }`,
    `.agent-panel__mic { width: 44px; height: 44px; min-width: 44px; min-height: 44px; padding: 0; border-radius: 50%; border: 1px solid var(--app-border); display: inline-flex; align-items: center; justify-content: center; line-height: 1; color: var(--app-text-secondary); }`,
    `.agent-panel__mic--active { color: var(--app-error); border-color: var(--app-error); animation: agent-panel-mic-pulse 1.2s infinite ease-in-out; }`,
    `@keyframes agent-panel-mic-pulse { 0%, 100% { box-shadow: 0 0 0 0 rgba(211, 47, 47, 0.35); } 50% { box-shadow: 0 0 0 6px rgba(211, 47, 47, 0); } }`
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AgentPanelComponent implements OnDestroy {
  @ViewChild('conversation') private conversationRef?: ElementRef<HTMLDivElement>;

  prompt = '';
  /** What the welcome offers to ask; choosing one fills the box, and the person sends it. */
  readonly ideas = ['What changed on this board this week?', 'Why is my bill higher this month?', 'Make a board for the support team'];
  messages: ChatMessage[] = [];

  // Core's assistant run machine (INC-03e): busy from sending until the
  // reply's first text, and thinking from RUN_STARTED until then, which
  // distinguishes "model is still reasoning" (many seconds for a thinking
  // model, with no tokens to show yet) from a stall.
  private readonly run = startAssistantRun();
  sending = false;
  thinking = false;

  // The assistant message currently being filled in by an in-flight AG-UI run -
  // TEXT_MESSAGE_CONTENT deltas and resolved CUSTOM ui-part events both append to it.
  private currentAssistantMessage?: ChatMessage;

  typingDotScales: number[] = [0.5, 0.5, 0.5, 0.5];
  private typingAnimationSub?: Subscription;

  // Tracks whether the user is following along at the bottom of the
  // conversation; a reply lands with an auto-scroll if so, or leaves a "New
  // reply" link if they've scrolled up to read history instead of yanking
  // their view out from under them.
  private userIsNearBottom = true;
  newReplyAvailable = false;

  private readonly speechRecognitionCtor: any =
    (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;
  private recognition: any;
  listening = false;
  readonly voiceInputSupported = !!this.speechRecognitionCtor;

  readAloud = false;
  readonly voiceOutputSupported = 'speechSynthesis' in window;

  constructor(
    private agentService: AgentService,
    private agentActionService: AgentActionService,
    private eventService: EventService,
    private cdr: ChangeDetectorRef
  ) {
    // The drawer hides this component on close rather than destroying it, so
    // a mic left listening or a reply still being read aloud would otherwise
    // keep running silently in the background — stop both when the panel closes.
    this.eventService.listenForCloseAgentPanelEvent().subscribe(() => {
      this.recognition?.stop();
      if (this.voiceOutputSupported) {
        window.speechSynthesis.cancel();
      }
    });
    // *Ask the assistant* on a problem anywhere in the app sends its question here.
    this.askSubscription = this.eventService.listenForAskAssistantEvent().subscribe((event) => this.send(String(event.data)));
    this.runSubscription = this.run.subscribe((view) => {
      if (view.busy && !this.sending) this.startTypingAnimation();
      if (!view.busy) this.stopTypingAnimation();
      this.sending = view.busy;
      this.thinking = view.thinking;
      this.cdr.markForCheck();
    });
  }

  private readonly askSubscription: Subscription;
  private readonly runSubscription: () => void;

  ngOnDestroy() {
    this.askSubscription.unsubscribe();
    this.runSubscription();
    this.run.stop();
    this.recognition?.stop();
    if (this.voiceOutputSupported) {
      window.speechSynthesis.cancel();
    }
    this.typingAnimationSub?.unsubscribe();
  }

  toggleListening() {
    if (!this.voiceInputSupported || this.sending) return;

    if (this.listening) {
      this.recognition?.stop();
      return;
    }

    this.recognition = new this.speechRecognitionCtor();
    this.recognition.lang = 'en-US';
    this.recognition.interimResults = true;
    this.recognition.continuous = false;

    this.recognition.onresult = (event: any) => {
      let transcript = '';
      for (let i = 0; i < event.results.length; i++) {
        transcript += event.results[i][0].transcript;
      }
      this.prompt = transcript;
      this.cdr.markForCheck();
    };

    this.recognition.onend = () => {
      this.listening = false;
      this.cdr.markForCheck();
    };

    this.recognition.onerror = () => {
      this.listening = false;
      this.cdr.markForCheck();
    };

    this.listening = true;
    this.recognition.start();
  }

  toggleReadAloud() {
    this.readAloud = !this.readAloud;
    if (!this.readAloud) {
      window.speechSynthesis.cancel();
    }
  }

  private speak(text: string) {
    if (!this.readAloud || !this.voiceOutputSupported || !text) return;
    window.speechSynthesis.cancel();
    window.speechSynthesis.speak(new SpeechSynthesisUtterance(text));
  }

  send(asked?: string) {
    const text = (asked ?? this.prompt).trim();
    const state = this.run.view().state;
    if (!text || (state !== 'idle' && state !== 'failed')) return;

    const userMessage: ChatMessage = {
      id: Date.now(),
      role: 'user',
      content: text
    };

    const earlier = this.messages;
    this.messages = [...this.messages, userMessage];
    if (asked === undefined) this.prompt = '';
    this.userIsNearBottom = true;
    this.run.send();
    this.cdr.markForCheck();
    this.scrollToBottom();

    this.agentService.chatStream(userMessage.content!, earlier).subscribe({
      next: (event) => this.handleAgUiEvent(event),
      error: () => {
        this.currentAssistantMessage = undefined;
        this.showAssistantError();
      },
    });
  }

  private handleAgUiEvent(event: AgUiEvent) {
    if (event.type !== 'RUN_ERROR') this.run.receive(event);
    switch (event.type) {
      case 'TEXT_MESSAGE_START': {
        const assistantMessage: ChatMessage = { id: Date.now() + 1, role: 'assistant', content: '', parts: [] };
        this.currentAssistantMessage = assistantMessage;
        this.messages = [...this.messages, assistantMessage];
        this.cdr.markForCheck();
        break;
      }
      case 'TEXT_MESSAGE_CONTENT': {
        if (!this.currentAssistantMessage) break;
        this.currentAssistantMessage.content = (this.currentAssistantMessage.content ?? '') + event.delta;
        this.cdr.markForCheck();
        if (this.userIsNearBottom) {
          this.scrollToBottom();
        }
        break;
      }
      case 'CUSTOM': {
        if (event.name !== 'ui-part' || !this.currentAssistantMessage) break;
        const message = this.currentAssistantMessage;
        this.resolvePart(event.value as AgentUiPart).subscribe((resolved) => {
          message.parts = [...(message.parts ?? []), resolved];
          this.cdr.markForCheck();
          if (this.userIsNearBottom) {
            this.scrollToBottom();
          }
        });
        break;
      }
      case 'RUN_FINISHED': {
        const message = this.currentAssistantMessage;
        this.currentAssistantMessage = undefined;
        this.cdr.markForCheck();
        if (message) {
          this.speak(message.content ?? '');
        }
        this.landReply();
        break;
      }
      case 'RUN_ERROR': {
        this.currentAssistantMessage = undefined;
        this.showAssistantError();
        break;
      }
      // TEXT_MESSAGE_END, TOOL_CALL_START/ARGS/END: no UI affordance yet, reserved
      // for a future "using tools…" indicator.
    }
  }

  private showAssistantError() {
    this.run.fail();
    this.messages = [
      ...this.messages,
      {
        id: Date.now() + 1,
        role: 'assistant',
        content: "Sorry, I couldn't reach the dashboard assistant. Please try again.",
      },
    ];
    this.cdr.markForCheck();
    this.landReply();
  }

  /** Auto-scrolls if the user was already following along; otherwise surfaces the jump link. */
  private landReply() {
    if (this.userIsNearBottom) {
      this.scrollToBottom();
    } else {
      this.newReplyAvailable = true;
    }
  }

  private startTypingAnimation() {
    this.typingAnimationSub?.unsubscribe();
    this.typingAnimationSub = interval(160).subscribe(() => {
      this.typingDotScales = this.typingDotScales.map(() => 0.45 + Math.random() * 0.65);
      this.cdr.markForCheck();
    });
  }

  private stopTypingAnimation() {
    this.typingAnimationSub?.unsubscribe();
    this.typingAnimationSub = undefined;
  }

  onConversationScroll() {
    const el = this.conversationRef?.nativeElement;
    if (!el) return;
    this.userIsNearBottom = el.scrollHeight - el.scrollTop - el.clientHeight < 80;
    if (this.userIsNearBottom) {
      this.newReplyAvailable = false;
    }
  }

  jumpToLatest() {
    this.newReplyAvailable = false;
    this.userIsNearBottom = true;
    this.scrollToBottom();
  }

  private scrollToBottom() {
    const el = this.conversationRef?.nativeElement;
    if (!el) return;
    // Deferred so it runs after Angular's DOM update for the content that
    // triggered this scroll, not against the pre-update scrollHeight.
    setTimeout(() => {
      el.scrollTop = el.scrollHeight;
    });
  }

  /** The guide's sections a reply drew on, which its links open (SPEC-INC-18, 18d). */
  sourcesOf(message: ChatMessage) {
    return message.parts?.find((part) => part.helpSources)?.helpSources;
  }

  switchBoard(boardId: number) {
    this.agentActionService.selectBoard(boardId);
  }

  close() {
    this.eventService.emitCloseAgentPanelEvent();
  }

  parsedPayload(part: AgentUiPart): Record<string, unknown> | undefined {
    return parsePayload(part);
  }

  a2uiNode(part: AgentUiPart): A2uiNode | undefined {
    return this.parsedPayload(part)?.['ui'] as A2uiNode | undefined;
  }

  mcpAppToolName(part: AgentUiPart): string | undefined {
    return this.parsedPayload(part)?.['toolName'] as string | undefined;
  }

  /** Confirm or cancel on an a2ui-card; the rule (only confirm adds the gadget) is in @armature/core. */
  handleA2uiAction(part: ChatPart, action: string) {
    const resolution = applyA2uiAction(part, action, this.agentActionService);
    if (!resolution) return;
    part.a2uiResolution = resolution;
    this.cdr.markForCheck();
  }

  /**
   * Resolves a ui part with the resolver registered for its componentType in @armature/core
   * (one Strategy per part type, so a new part type never edits this panel). Most parts apply
   * themselves there, for example adding the gadget; a2ui-card is the exception and waits for
   * handleA2uiAction.
   */
  private resolvePart(part: AgentUiPart): Observable<ChatPart> {
    return from(resolveUiPart(part, this.agentActionService));
  }
}
