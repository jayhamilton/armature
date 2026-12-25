package com.addf.backend.armature.agent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.addf.backend.armature.answer.Answer;
import com.addf.backend.armature.answer.AnswerGadget;
import com.addf.backend.armature.answer.AnswerRepresentations;
import com.addf.backend.armature.answer.AnswerService;
import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardChange;
import com.addf.backend.armature.board.BoardComposition;
import com.addf.backend.armature.board.BoardCompositionLinks;
import com.addf.backend.armature.board.BoardCompositionRepresentations;
import com.addf.backend.armature.board.BoardCompositionService;
import com.addf.backend.armature.board.BoardLinks;
import com.addf.backend.armature.board.BoardProposal;
import com.addf.backend.armature.board.BoardRepresentations;
import com.addf.backend.armature.board.BoardRow;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.board.GadgetInstance;
import com.addf.backend.armature.datasource.DataView;
import com.addf.backend.armature.datasource.DataViewCatalog;
import com.addf.backend.armature.help.HelpPage;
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
 * The assistant's four tools: it reads boards by following their links ({@code navigate_boards}), changes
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

    private static final Pattern BOARD = Pattern.compile("^/board/([^/?#]+)$");
    private static final Pattern COMPOSITION = Pattern.compile("^/boardComposition/([^/?#]+)$");
    /** The most of an answer's data the model is given, in characters, so a large table cannot fill its context. */
    private static final int MAX_DATA = 4_000;
    private static final String NOT_SIGNED_IN = "The person is not signed in, so no board can be read or "
            + "changed. Ask them to sign in to Armature first.";

    private final BoardService boards;
    private final BoardLinks boardLinks;
    private final BoardCompositionService compositions;
    private final BoardCompositionLinks compositionLinks;
    private final HelpSearch help;
    private final GadgetLibrary library;
    private final DataViewCatalog views;
    private final AnswerService answers;
    private final JsonMapper json;

    public AgentTools(BoardService boards, BoardLinks boardLinks, BoardCompositionService compositions,
            BoardCompositionLinks compositionLinks, HelpSearch help, GadgetLibrary library, DataViewCatalog views,
            AnswerService answers, JsonMapper json) {
        this.boards = boards;
        this.boardLinks = boardLinks;
        this.compositions = compositions;
        this.compositionLinks = compositionLinks;
        this.help = help;
        this.library = library;
        this.views = views;
        this.answers = answers;
        this.json = json;
    }

    @Tool(name = "navigate_boards", description = "Read Armature by following links. With no href: the "
            + "boards the person can see, each with its href. With a board's href (/board/{id}): its title, "
            + "state, rows, gadgets with their ids, and the links for what the person may do with it now. "
            + "With a composition's href (/boardComposition/{id}): a proposal and its changes. Never changes "
            + "anything. Use it to find a board, see what is on it, or check what is allowed.")
    public String navigateBoards(
            @ToolParam(required = false, description = "The href to read, from an earlier answer; leave out to start "
                    + "from the list of boards.") String href,
            ToolContext context) {
        Actor actor = actor(context);
        if (actor == null) {
            return NOT_SIGNED_IN;
        }
        recorder(context).record(new ToolCall("navigate_boards", text(Map.of("href", href == null ? "" : href))), null);
        return ActingAs.actor(actor, () -> navigate(actor, href));
    }

    private String navigate(Actor actor, String href) {
        try {
            String address = href == null ? "" : href.trim();
            Matcher board = BOARD.matcher(address);
            Matcher composition = COMPOSITION.matcher(address);
            if (address.isEmpty() || address.equals("/") || address.equals("/board")) {
                return text(boardList(actor));
            }
            if (board.matches()) {
                return text(boardView(actor, boards.board(actor, board.group(1))));
            }
            if (composition.matches()) {
                return text(compositionView(actor, compositions.composition(actor, composition.group(1))));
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
        return ActingAs.actor(actor, () -> compose(actor, recorder, boardId, title, description, rows));
    }

    private String compose(Actor actor, AgentToolCallRecorder recorder, String boardId, String title,
            String description, List<ComposedRow> rows) {
        try {
            Board base = boardId == null || boardId.isBlank() ? null : boards.board(actor, boardId);
            List<String> unknown = new ArrayList<>();
            BoardProposal proposal = proposal(base, title, description, rows == null ? List.of() : rows, unknown);
            if (!unknown.isEmpty()) {
                return "There is no gadget type " + String.join(", ", unknown) + ". Use only these types:\n"
                        + library.catalog();
            }
            BoardComposition composition = compositions.propose(actor, base == null ? null : base.id(), proposal);
            String href = BoardCompositionRepresentations.href(composition.id());
            recorder.record(new ToolCall("compose_board", text(Map.of("boardId", boardId == null ? "" : boardId,
                    "title", title))), new AgentUiPart(recorder.nextPartId(), "component", null, "board-composition",
                            text(Map.of("href", href, "id", composition.id()))));
            return "Proposed " + href + " with " + composition.changes().size() + " changes:\n"
                    + String.join("\n", composition.changes().stream().map(AgentTools::describe).toList())
                    + "\nNothing has changed yet: the person sees this diff and applies or rejects it. Tell them in "
                    + "one or two sentences what the proposal does.";
        } catch (ProblemException problem) {
            return refused(problem);
        }
    }

    @Tool(name = "search_help", description = "Search Armature's help pages: what an error or problem means "
            + "and what to do about it, what a link or action does, and what a gadget is for. Use it for any "
            + "question about how Armature works or why something was refused, and cite the page's href.")
    public String searchHelp(@ToolParam(description = "The question or the problem's words, for example "
            + "'board-read-only' or 'why is my board locked'.") String question, ToolContext context) {
        recorder(context).record(new ToolCall("search_help", text(Map.of("question", question))), null);
        List<HelpPage> pages = help.search(question == null ? "" : question, 3);
        if (pages.isEmpty()) {
            return "No help page matches. Say so rather than guessing.";
        }
        List<Map<String, Object>> found = new ArrayList<>();
        for (HelpPage page : pages) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("title", page.frontMatter().getOrDefault("title", page.slug()));
            entry.put("href", "/help/" + page.section() + "/" + page.slug());
            entry.put("text", page.body().length() > 1500 ? page.body().substring(0, 1500) + "..." : page.body());
            found.add(entry);
        }
        return text(Map.of("pages", found, "cite", "Answer from these pages and give the href of the one you used."));
    }

    @Tool(name = "answer_with_gadget", description = "Answer a question about the person's services or bill "
            + "with live data. Reads one data view now and shows the answer as a gadget, which the person can pin "
            + "to a board to keep it current. Returns the data: answer from it in one or two sentences. Use it "
            + "when the person asks what, how much, how many, or whether, about something a data view covers.")
    public String answerWithGadget(
            @ToolParam(description = "The person's question, in their words.") String question,
            @ToolParam(description = "The data view to read: one of the view ids, such as fiber-connection.")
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
        DataView found = views.view(view).orElse(null);
        if (found == null) {
            return "There is no data view '" + view + "'. Use one of these ids:\n" + views.catalog();
        }
        String gadgetType = type == null || type.isBlank() ? found.gadgetType() : type.strip();
        if (library.entry(gadgetType).isEmpty()) {
            return "There is no gadget type '" + gadgetType + "'. Leave type out, or use one of these:\n"
                    + library.catalog();
        }
        String gadgetTitle = title == null || title.isBlank() ? found.title() : title.strip();
        Map<String, Object> properties = new LinkedHashMap<>(library.newGadget(gadgetType, gadgetTitle, found.values()));
        properties.put("dataSource", found.dataSource());
        try {
            Answer answer = ActingAs.actor(actor, () -> answers.answer(actor, question,
                    new AnswerGadget(library.componentType(gadgetType), gadgetTitle, properties)));
            String href = AnswerRepresentations.href(answer.id());
            recorder.record(new ToolCall("answer_with_gadget", text(Map.of("question", question == null ? "" : question,
                    "view", found.id()))), new AgentUiPart(recorder.nextPartId(), "component", null, "answer",
                            text(Map.of("href", href, "id", answer.id()))));
            String data = text(answer.value());
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("answer", href);
            result.put("view", found.description());
            result.put("data", data.length() > MAX_DATA ? data.substring(0, MAX_DATA) + "..." : data);
            result.put("next", "Answer the question from this data in one or two sentences. The person sees the "
                    + "data as a gadget below your reply and can pin it, so do not list the data back.");
            return text(result);
        } catch (ProblemException problem) {
            return refused(problem);
        }
    }

    /** Turns the model's rows into a proposal; gadget types the library lacks are collected, not proposed. */
    private BoardProposal proposal(Board base, String title, String description, List<ComposedRow> rows,
            List<String> unknown) {
        List<BoardProposal.ProposedRow> proposedRows = new ArrayList<>();
        for (ComposedRow row : rows) {
            List<BoardProposal.ProposedGadget> gadgets = new ArrayList<>();
            for (ComposedGadget gadget : row.gadgets() == null ? List.<ComposedGadget>of() : row.gadgets()) {
                GadgetInstance existing = base == null || gadget.id() == null ? null : base.gadget(gadget.id()).orElse(null);
                Map<String, Object> properties;
                if (existing != null) {
                    properties = gadget.values() == null || gadget.values().isEmpty() ? null
                            : library.changed(existing.properties(), gadget.values());
                } else if (gadget.type() == null || library.entry(gadget.type()).isEmpty()) {
                    unknown.add("'" + gadget.type() + "'");
                    continue;
                } else {
                    properties = library.newGadget(gadget.type(), gadget.title(), gadget.values());
                }
                gadgets.add(new BoardProposal.ProposedGadget(gadget.id(), existing == null ? library.componentType(gadget.type()) : null,
                        gadget.title(), gadget.column(), properties));
            }
            proposedRows.add(new BoardProposal.ProposedRow(row.id(), row.layout() == null ? "one_col" : row.layout(),
                    gadgets));
        }
        return new BoardProposal(title, description == null && base != null ? base.details().description()
                : description, proposedRows);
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
        return Map.of("boards", list, "next", "Read a board with navigate_boards and its href; propose a new "
                + "board with compose_board and no boardId.", "gadgetTypes", library.catalog().split("\n"));
    }

    private Map<String, Object> boardView(Actor actor, Board board) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", board.id());
        view.put("href", BoardRepresentations.boardHref(board.id()));
        view.put("title", board.details().title());
        view.put("description", board.details().description());
        view.put("state", board.state().name());
        List<Map<String, Object>> rows = new ArrayList<>();
        for (BoardRow row : board.rows()) {
            List<Map<String, Object>> gadgets = new ArrayList<>();
            for (int column = 0; column < row.layout().columnCount(); column++) {
                for (GadgetInstance gadget : board.column(row.id(), column)) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("id", gadget.id());
                    entry.put("type", gadget.type());
                    entry.put("title", gadget.title());
                    entry.put("column", column);
                    gadgets.add(entry);
                }
            }
            rows.add(Map.of("id", row.id(), "layout", row.layout().value(), "gadgets", gadgets));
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
