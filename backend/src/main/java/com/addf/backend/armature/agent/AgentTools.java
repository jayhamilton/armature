package com.addf.backend.armature.agent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.addf.backend.armature.answer.Answer;
import com.addf.backend.armature.answer.AnswerRepresentations;
import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardChange;
import com.addf.backend.armature.board.BoardComposition;
import com.addf.backend.armature.board.BoardCompositionLinks;
import com.addf.backend.armature.board.BoardCompositionRepresentations;
import com.addf.backend.armature.board.BoardCompositionService;
import com.addf.backend.armature.board.BoardLinks;
import com.addf.backend.armature.board.BoardRepresentations;
import com.addf.backend.armature.board.BoardRow;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.board.GadgetInstance;
import com.addf.backend.armature.help.HelpPage;
import com.addf.backend.armature.help.HelpPageProvider;
import com.addf.backend.armature.help.HelpPassage;
import com.addf.backend.armature.help.HelpRetriever;
import com.addf.backend.armature.help.HelpSearch;
import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.ProblemException;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.mcp.McpToolUtils;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * The assistant's own tools: it reads boards, and since SPEC-INC-20 the capabilities installed, by following their
 * links ({@code navigate_boards}, with {@link NavigableResources} for what is not a board), changes
 * them by proposing a whole board ({@code compose_board}), explains errors from the help catalog
 * ({@code search_help}) (SPEC-INC-03, 03b, down from seven), and answers questions with live data as a
 * gadget the person can pin ({@code answer_with_gadget}, SPEC-INC-05, decision 4). Each acts as the person the request is
 * for, through {@link BoardService} and {@link BoardCompositionService}, so the assistant can do exactly
 * what that person could do, and a rule removed on the server is an option removed for the assistant.
 *
 * <p>The person comes from the tool context ({@link #ACTOR_KEY}), put there by whoever starts the turn:
 * the chat endpoint, or the MCP server from 03c. Every problem the services raise is returned to the
 * model as text with its help page, never thrown, so the model can explain it.
 */
@Component
public class AgentTools {

    public static final String ACTOR_KEY = "actor";
    public static final String RECORDER_KEY = "agentToolCallRecorder";
    /** The href of the board on the person's screen, in a chat turn. */
    public static final String OPEN_BOARD_KEY = "openBoard";
    /** Set in a chat turn, where a person sees each change with its Undo. */
    public static final String CHAT_KEY = "chat";
    /** Set when the request only adds, moves, or removes gadgets: a board is then read without what its gadgets say and show. */
    public static final String SHAPE_ONLY_KEY = "shapeOnly";

    private static final Pattern BOARD = Pattern.compile("^/board/([^/?#]+)$");
    private static final Pattern COMPOSITION = Pattern.compile("^/boardComposition/([^/?#]+)$");
    /** The most of an answer's data the model is given, in characters, so a large table cannot fill its context. */
    private static final int MAX_DATA = 4_000;
    /** How many guide sections {@code search_help} returns, and the most of each (SPEC-INC-18, 18c). */
    static final int MOST_SECTIONS = 4;
    static final int MAX_SECTION = 1_200;
    private static final String NOT_SIGNED_IN = "The person is not signed in, so no board can be read or "
            + "changed. Ask them to sign in to Armature first.";

    private final BoardService boards;
    private final BoardLinks boardLinks;
    private final BoardCompositionService compositions;
    private final BoardCompositionLinks compositionLinks;
    private final HelpSearch help;
    private final GadgetLibrary library;
    private final AgentActions actions;
    private final GadgetContents gadgets;
    private final List<NavigableResources> resources;
    private final JsonMapper json;

    public AgentTools(BoardService boards, BoardLinks boardLinks, BoardCompositionService compositions,
            BoardCompositionLinks compositionLinks, HelpSearch help, GadgetLibrary library, AgentActions actions,
            GadgetContents gadgets, List<NavigableResources> resources, JsonMapper json) {
        this.boards = boards;
        this.boardLinks = boardLinks;
        this.compositions = compositions;
        this.compositionLinks = compositionLinks;
        this.help = help;
        this.library = library;
        this.actions = actions;
        this.gadgets = gadgets;
        this.resources = List.copyOf(resources);
        this.json = json;
    }

    @Tool(name = "navigate_boards", description = "Read Armature by following links. With no href: the "
            + "boards the person can see, each with its href, and the hrefs of what else can be read, such as "
            + "the capabilities. With a board's href (/board/{id}): its title, state, rows, gadgets with their ids, "
            + "and the links for what the person may do with it now. With a composition's href "
            + "(/boardComposition/{id}): a proposal and its changes. With /capability: the capabilities (connected "
            + "services and extensions) installed, each with its state and what it adds; with /capability/{id}: "
            + "one capability's data views, gadgets, skills, and tools, and why a tool is not offered. Never "
            + "changes anything. Use it to find a board, see what is on it, check what is allowed, or say what is "
            + "installed and configured.")
    public String navigateBoards(
            @ToolParam(required = false, description = "The href to read, from an earlier answer; leave out to start "
                    + "from the list of boards.") String href,
            ToolContext context) {
        Actor actor = actor(context);
        if (actor == null) {
            return NOT_SIGNED_IN;
        }
        recorder(context).record(new ToolCall("navigate_boards", text(Map.of("href", href == null ? "" : href))), null);
        boolean contents = !Boolean.TRUE.equals(context.getContext().get(SHAPE_ONLY_KEY));
        return ActingAs.actor(actor, () -> navigate(actor, href, contents));
    }

    private String navigate(Actor actor, String href, boolean contents) {
        try {
            String address = href == null ? "" : href.trim();
            Matcher board = BOARD.matcher(address);
            Matcher composition = COMPOSITION.matcher(address);
            if (address.isEmpty() || address.equals("/") || address.equals("/board")) {
                return text(boardList(actor));
            }
            if (board.matches()) {
                return text(boardView(actor, boards.board(actor, board.group(1)), contents));
            }
            if (composition.matches()) {
                return text(compositionView(actor, compositions.composition(actor, composition.group(1))));
            }
            for (NavigableResources family : resources) {
                Optional<Map<String, Object>> read = family.read(actor, address);
                if (read.isPresent()) {
                    return text(read.get());
                }
            }
            return "Armature has nothing at '" + address + "' for this tool. Call navigate_boards with no href "
                    + "and follow the hrefs it gives.";
        } catch (ProblemException problem) {
            return refused(problem);
        }
    }

    @Tool(name = "compose_board", description = "Propose a whole board: the title and every row with its gadgets, "
            + "as it should look afterwards. For an existing board, read it with navigate_boards first and give "
            + "boardId; keep the id of each row and gadget that stays, leave out the ones to remove, and add new "
            + "ones without an id. Leave boardId out to propose a new board. Nothing changes until the person "
            + "applies the proposal, so describe it as a proposal. Call it once per message.")
    public String composeBoard(
            @ToolParam(required = false, description = "The id of the board to reshape; leave out for a new board.")
            String boardId,
            @ToolParam(description = "The board's title.") String title,
            @ToolParam(required = false, description = "The board's description.") String description,
            @ToolParam(description = "Every row, top to bottom, with its gadgets.") List<ComposedRow> rows,
            ToolContext context) {
        Actor actor = actor(context);
        if (actor == null) {
            return NOT_SIGNED_IN;
        }
        AgentToolCallRecorder recorder = recorder(context);
        if (recorder.composedThisTurn()) {
            return "Not proposing again: one proposal per message, and one was already made. Tell the person "
                    + "what it does; they can ask for more changes in their next message.";
        }
        return compose(actor, recorder, boardId, title, description, rows);
    }

    private String compose(Actor actor, AgentToolCallRecorder recorder, String boardId, String title,
            String description, List<ComposedRow> rows) {
        try {
            BoardComposition composition = actions.compose(actor, boardId, title, description, rows).composition();
            String href = BoardCompositionRepresentations.href(composition.id());
            recorder.record(new ToolCall("compose_board", text(Map.of("boardId", boardId == null ? "" : boardId,
                    "title", title))), new AgentUiPart(recorder.nextPartId(), "component", null, "board-composition",
                            text(Map.of("href", href, "id", composition.id()))));
            return "Proposed " + href + " with " + composition.changes().size() + " changes:\n"
                    + String.join("\n", composition.changes().stream().map(AgentTools::describe).toList())
                    + "\nNothing has changed yet: the person sees this diff and applies or rejects it. Tell them in "
                    + "one or two sentences what the proposal does.";
        } catch (AgentActions.UnknownChoice unknown) {
            return unknown.detail() + " " + unknown.guidance();
        } catch (ProblemException problem) {
            return refused(problem);
        }
    }

    @Tool(name = "update_gadget", description = "Write into one gadget that is already on a board: the words of a "
            + "Text gadget, or a gadget's title, subtitle, or labels. Use it whenever the person wants something "
            + "written, put, summarized, or changed in a gadget, instead of answering only in the chat. A Text "
            + "gadget's words are its field content, in Markdown. Give the finished text itself, never a "
            + "description of it. Only the fields you give change, and the person can undo it.")
    public String updateGadget(
            @ToolParam(description = "The gadget: its id, its title, or its type in words, such as 'text'.")
            String gadget,
            @ToolParam(description = "The new values by field, such as {\"content\": \"## Summary\\nSales are up.\"}.")
            Map<String, Object> values,
            @ToolParam(required = false, description = "The board's id; leave out for the board on screen.")
            String boardId,
            ToolContext context) {
        Actor actor = actor(context);
        if (actor == null) {
            return NOT_SIGNED_IN;
        }
        String board = boardId == null || boardId.isBlank() ? openBoard(context) : boardId(boardId);
        if (board == null) {
            return "Say which board: call navigate_boards with no href, then give its boardId.";
        }
        AgentToolCallRecorder recorder = recorder(context);
        ToolCall call = new ToolCall("update_gadget", text(Map.of("gadget", gadget == null ? "" : gadget,
                "values", values == null ? Map.of() : values)));
        try {
            AgentActions.Updated updated = actions.updateGadget(actor, board, gadget, values, personIsWatching(context));
            BoardComposition composition = updated.composition();
            String href = BoardCompositionRepresentations.href(composition.id());
            recorder.record(call, new AgentUiPart(recorder.nextPartId(), "component", null, "board-composition",
                    text(Map.of("href", href, "id", composition.id(), "applied", updated.applied()))));
            String fields = String.join(", ", updated.fields());
            return updated.applied()
                    ? "Done: " + fields + " of the gadget '" + updated.gadgetTitle() + "' changed on the board. The "
                            + "person sees the change with an Undo button. Say in one sentence what you wrote; do not repeat it."
                    : "Proposed " + href + ", which changes " + fields + " of the gadget '" + updated.gadgetTitle()
                            + "'. Nothing has changed yet: the person applies or rejects it.";
        } catch (AgentActions.UnknownChoice unknown) {
            recorder.record(call, null);
            return unknown.detail() + " " + unknown.guidance();
        } catch (ProblemException problem) {
            recorder.record(call, null);
            return refused(problem);
        }
    }

    /** The board on the person's screen, which a chat turn carries; null for anyone else. */
    private static String openBoard(ToolContext context) {
        return context != null && context.getContext().get(OPEN_BOARD_KEY) instanceof String href ? boardId(href) : null;
    }

    private static String boardId(String idOrHref) {
        Matcher href = BOARD.matcher(idOrHref.strip());
        return href.matches() ? href.group(1) : idOrHref.strip();
    }

    /**
     * Whether a person sees this turn's changes as they happen, with their Undo: only in the chat panel. An outside
     * agent's change waits for the person instead, as its proposals do.
     */
    private static boolean personIsWatching(ToolContext context) {
        return context != null && Boolean.TRUE.equals(context.getContext().get(CHAT_KEY));
    }

    @Tool(name = "search_help", description = "Search Armature's user guide and developer guide, section by section: "
            + "how to do something, what a setting, gadget, link, or action does, and what an error or refusal means and "
            + "what to do about it. Answer only from the sections it returns, and link the one you used as [title](href).")
    public String searchHelp(@ToolParam(description = "The question in the person's words, or the problem's words, "
            + "for example 'how do I share a board' or 'board-read-only'.") String question, ToolContext context) {
        recorder(context).record(new ToolCall("search_help", text(Map.of("question", question))), null);
        List<HelpPassage> passages = help.passages(question == null ? "" : question, MOST_SECTIONS).stream()
                .map(HelpRetriever.Ranked::passage).toList();
        if (passages.isEmpty()) {
            return "No section of the guides matches. Say the guide does not cover it rather than guessing.";
        }
        recorder(context).offerHelp(passages);
        List<Map<String, Object>> found = new ArrayList<>();
        for (HelpPassage passage : passages) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("title", passage.title());
            entry.put("section", passage.heading());
            entry.put("guide", passage.guide());
            entry.put("href", passage.href());
            entry.put("source", HelpPageProvider.SECTION.equals(passage.section()) ? "a connected service" : "Armature");
            entry.put("text", passage.text().length() > MAX_SECTION ? passage.text().substring(0, MAX_SECTION) + "..."
                    : passage.text());
            found.add(entry);
        }
        return text(Map.of("passages", found, "cite", "Answer only from these passages. Link the one you used as "
                + "[title](href). If none answers the question, say the guide does not cover it."));
    }

    @Tool(name = "answer_with_gadget", description = "Answer a question about the person's services or bill "
            + "with live data. Reads one data view now and shows the answer as a gadget, which the person can pin "
            + "to a board to keep it current. Returns the data: answer from it in one or two sentences. Use it "
            + "when the person asks what, how much, how many, or whether, about something a data view covers.")
    public String answerWithGadget(
            @ToolParam(description = "The person's question, in their words.") String question,
            @ToolParam(description = "The data view to read: one of the view ids, such as site-speed.")
            String view,
            @ToolParam(required = false, description = "A title for the gadget; leave out to use the view's own.")
            String title,
            @ToolParam(required = false, description = "A gadget type to show it in instead of the view's own, "
                    + "such as BarChartComponent; usually left out.") String type,
            ToolContext context) {
        Actor actor = actor(context);
        if (actor == null) {
            return NOT_SIGNED_IN;
        }
        AgentToolCallRecorder recorder = recorder(context);
        try {
            AgentActions.Answered answered = actions.answer(actor, question, view, title, type);
            Answer answer = answered.answer();
            String href = AnswerRepresentations.href(answer.id());
            recorder.record(new ToolCall("answer_with_gadget", text(Map.of("question", question == null ? "" : question,
                    "view", answered.view().id()))), new AgentUiPart(recorder.nextPartId(), "component", null, "answer",
                            text(Map.of("href", href, "id", answer.id()))));
            String data = text(answer.value());
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("answer", href);
            result.put("view", answered.view().description());
            result.put("data", data.length() > MAX_DATA ? data.substring(0, MAX_DATA) + "..." : data);
            result.put("next", "If the person asked for this to be written or put in a gadget, call update_gadget with "
                    + "the finished text now. Otherwise answer the question from this data in one or two sentences: the "
                    + "person sees the data as a gadget below your reply and can pin it, so do not list the data back.");
            return text(result);
        } catch (AgentActions.UnknownChoice unknown) {
            return unknown.detail() + " " + unknown.guidance();
        } catch (ProblemException problem) {
            return refused(problem);
        }
    }

    private Map<String, Object> boardList(Actor actor) {
        List<Map<String, Object>> list = boards.boards(actor).stream().map(board -> {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", board.id());
            entry.put("href", BoardRepresentations.boardHref(board.id()));
            entry.put("title", board.details().title());
            entry.put("state", board.state().name());
            return entry;
        }).toList();
        Map<String, Object> start = new LinkedHashMap<>();
        start.put("boards", list);
        start.put("next", "Read a board with navigate_boards and its href; propose a new board with compose_board and "
                + "no boardId.");
        start.put("gadgetTypes", library.catalog().split("\n"));
        if (!resources.isEmpty()) {
            List<Map<String, Object>> more = resources.stream().map(family -> {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("name", family.name());
                entry.put("href", family.href());
                entry.put("tells", family.description());
                return entry;
            }).toList();
            start.put("alsoReadable", more);
        }
        return start;
    }

    private Map<String, Object> boardView(Actor actor, Board board, boolean withContents) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", board.id());
        view.put("href", BoardRepresentations.boardHref(board.id()));
        view.put("title", board.details().title());
        view.put("description", board.details().description());
        view.put("state", board.state().name());
        Map<String, Map<String, Object>> contents = withContents ? gadgets.of(actor, board) : Map.of();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (BoardRow row : board.rows()) {
            List<Map<String, Object>> placed = new ArrayList<>();
            for (int column = 0; column < row.layout().columnCount(); column++) {
                for (GadgetInstance gadget : board.column(row.id(), column)) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("id", gadget.id());
                    entry.put("type", gadget.type());
                    entry.put("title", gadget.title());
                    entry.put("column", column);
                    entry.putAll(contents.getOrDefault(gadget.id(), Map.of()));
                    placed.add(entry);
                }
            }
            rows.add(Map.of("id", row.id(), "layout", row.layout().value(), "gadgets", placed));
        }
        view.put("rows", rows);
        view.put("links", hrefs(boardLinks.board(actor, board)));
        view.put("canCompose", hrefs(boardLinks.board(actor, board)).containsKey("arm:configure"));
        return view;
    }

    private Map<String, Object> compositionView(Actor actor, BoardComposition composition) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("href", BoardCompositionRepresentations.href(composition.id()));
        view.put("state", composition.state().name());
        view.put("board", BoardRepresentations.boardHref(composition.boardId()));
        view.put("changes", composition.changes().stream().map(AgentTools::describe).toList());
        view.put("links", hrefs(compositionLinks.composition(actor, composition)));
        return view;
    }

    /** A {@code _links} object as relation to href, without {@code self} and the CURIE. */
    private static Map<String, String> hrefs(Map<String, Object> links) {
        Map<String, String> hrefs = new LinkedHashMap<>();
        links.forEach((relation, link) -> {
            if (link instanceof Map<?, ?> map && !relation.equals("self")) {
                hrefs.put(relation, String.valueOf(map.get("href")));
            }
        });
        return hrefs;
    }

    private static String describe(BoardChange change) {
        String subject = change.title() != null ? " '" + change.title() + "'" : change.row() != null ? " row " + change.row() : "";
        String to = change.to() instanceof String value ? " to " + value : "";
        return "- " + change.op() + subject + to;
    }

    private static String refused(ProblemException problem) {
        return "Refused: " + problem.detail() + " (" + problem.type().slug() + "; help: " + problem.type().helpHref()
                + "). Nothing changed. Tell the person why, using that help page.";
    }

    private String text(Object value) {
        return json.writeValueAsString(value);
    }

    /**
     * The person the tool acts for: put in the tool context by the chat endpoint, or, for an MCP call, in
     * the MCP transport context from the request's token (INC-03c).
     */
    private static Actor actor(ToolContext context) {
        if (context == null) {
            return null;
        }
        if (context.getContext().get(ACTOR_KEY) instanceof Actor actor) {
            return actor;
        }
        return McpToolUtils.getMcpExchange(context)
                .map(exchange -> exchange.transportContext().get(ActingAs.MCP_ACTOR))
                .filter(Actor.class::isInstance).map(Actor.class::cast).orElse(null);
    }

    private static AgentToolCallRecorder recorder(ToolContext context) {
        Object recorder = context == null ? null : context.getContext().get(RECORDER_KEY);
        return recorder instanceof AgentToolCallRecorder found ? found : new AgentToolCallRecorder();
    }

    /** A row as the model proposes it. */
    public record ComposedRow(
            @ToolParam(required = false, description = "The row's id, to keep an existing row.") String id,
            @ToolParam(description = "one_col, one_col_full, two_col_equal, two_col_narrow_wide, two_col_wide_narrow, "
                    + "three_col_equal, or masonry.") String layout,
            @ToolParam(description = "The row's gadgets, top to bottom.") List<ComposedGadget> gadgets) {
    }

    /** A gadget as the model proposes it. */
    public record ComposedGadget(
            @ToolParam(required = false, description = "The gadget's id, to keep an existing gadget.") String id,
            @ToolParam(required = false, description = "The gadget type, for a new gadget: one of the library's "
                    + "component types, such as NumberCardComponent.") String type,
            @ToolParam(description = "The gadget's title.") String title,
            @ToolParam(required = false, description = "The column in its row, from 0.") Integer column,
            @ToolParam(required = false, description = "Property values by key, such as {\"subtitle\": \"This month\"}.")
            Map<String, Object> values) {
    }
}
