package com.addf.backend.armature.mcpapp;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.addf.backend.armature.agent.GadgetLibrary;
import com.addf.backend.armature.answer.Answer;
import com.addf.backend.armature.answer.AnswerGadget;
import com.addf.backend.armature.answer.AnswerService;
import com.addf.backend.armature.answer.PinnedAnswer;
import com.addf.backend.armature.answer.PinnedAnswerRepresentations;
import com.addf.backend.armature.answer.PinnedAnswerService;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.mcpapp.ChartPresentationChoice.Presentation;
import com.addf.backend.armature.problem.ProblemException;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.ElicitResult;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.ai.mcp.annotation.McpResource;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.ai.mcp.annotation.context.McpSyncRequestContext;
import org.springframework.ai.mcp.annotation.context.StructuredElicitResult;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Armature's second MCP App (see {@link BoardSummaryApp} for the first, and the tool and {@code ui://}
 * resource pattern it follows). Renders bar, area, and pie charts from data the caller supplies, with
 * Chart.js vendored inline in {@code charts.html}.
 *
 * <p>Before rendering, it asks the calling client, through a real MCP elicitation, whether the chart is
 * for the person's Armature dashboard or only this conversation. Since INC-05d a <em>dashboard gadget</em>
 * answer does what it says (SPEC-INC-05, 05d): when the MCP request carries a signed in person (INC-03c),
 * the chart becomes an answer whose data source is the chart's own data ({@code StaticJsonSource}), and
 * the answer is pinned to that person's board, the one they last pinned to or a new <em>Pinned answers</em>
 * board, through the same {@link PinnedAnswerService} the assistant panel's Pin uses. The result says
 * where it went, or why it was not pinned; the chart is shown either way.
 */
@PrimaryAdapter
@Component
public class ChartsApp {

    static final String RESOURCE_URI = "ui://armature/charts.html";
    private static final String RESOURCE_CLASSPATH_PATH = "mcp-apps/charts.html";

    private static final Set<String> VALID_CHART_TYPES = Set.of("bar", "area", "pie");

    /** The gadget that shows each chart type on a board. */
    private static final Map<String, String> GADGET_TYPES = Map.of("bar", "BarChartComponent", "area",
            "AreaChartComponent", "pie", "PieChartComponent");

    private final AnswerService answers;
    private final PinnedAnswerService pinnedAnswers;
    private final BoardService boards;
    private final GadgetLibrary library;

    public ChartsApp(AnswerService answers, PinnedAnswerService pinnedAnswers, BoardService boards,
            GadgetLibrary library) {
        this.answers = answers;
        this.pinnedAnswers = pinnedAnswers;
        this.boards = boards;
        this.library = library;
    }

    @McpTool(
            name = "present_chart",
            title = "Present chart",
            description = "Render an interactive bar, area, or pie chart from data you supply: labels plus "
                    + "one or more numeric series. Before rendering, asks the user (via elicitation) whether "
                    + "the chart should be pinned to their Armature dashboard as a gadget or just shown in "
                    + "this conversation; a dashboard gadget is pinned to their board, and the result says "
                    + "which. Use this whenever the user asks to chart, plot, graph, or visualize data, as "
                    + "opposed to a tool that changes the board directly.",
            metaProvider = ChartsUiMeta.class,
            // Same override as present_board_summary and for the same reason: this
            // never mutates board state, only asks a display-preference question and
            // renders. Left at the annotation's defaults (readOnlyHint=false,
            // destructiveHint=true) a host would flag a chart render as destructive.
            annotations = @McpAnnotations(
                    readOnlyHint = true,
                    destructiveHint = false,
                    idempotentHint = true,
                    openWorldHint = false
            )
    )
    public CallToolResult presentChart(
            @McpToolParam(required = true, description = "Chart type: \"bar\", \"area\", or \"pie\".")
            String chartType,
            @McpToolParam(required = true, description = "Chart title.")
            String title,
            @McpToolParam(required = true, description = "Category labels - the x-axis (bar/area) or the pie "
                    + "slice names.")
            List<String> labels,
            @McpToolParam(required = true, description = "One or more data series to plot, each with a name "
                    + "and one numeric value per label. Pie charts use only the first series.")
            List<ChartSeries> series,
            McpSyncRequestContext requestContext
    ) {
        String resolvedType = VALID_CHART_TYPES.contains(chartType) ? chartType : "bar";
        Presentation presentation = choosePresentation(requestContext, title);

        Map<String, Object> structuredContent = new LinkedHashMap<>();
        structuredContent.put("chartType", resolvedType);
        structuredContent.put("title", title);
        structuredContent.put("labels", labels);
        structuredContent.put("series", toSeriesMaps(series));
        structuredContent.put(
                "presentation",
                presentation == Presentation.DASHBOARD_GADGET ? "dashboard_gadget" : "chat_response"
        );

        String presentationLabel = presentation == Presentation.DASHBOARD_GADGET
                ? "as a dashboard gadget"
                : "in this conversation";
        String where = "";
        if (presentation == Presentation.DASHBOARD_GADGET) {
            Object pinned = pin(requestContext, resolvedType, title, labels, series);
            if (pinned instanceof Map<?, ?> found) {
                structuredContent.put("pinnedAnswer", found);
                where = " It is pinned to the board \"" + ((Map<?, ?>) found.get("board")).get("title") + "\".";
            } else {
                structuredContent.put("pinRefused", pinned);
                where = " It was not pinned: " + pinned;
            }
        }
        String textSummary = "Rendered a " + resolvedType + " chart, \"" + title + "\", with " + series.size()
                + " series across " + labels.size() + " categories, presented " + presentationLabel + "." + where;

        return CallToolResult.builder()
                .addTextContent(textSummary)
                .structuredContent(structuredContent)
                .build();
    }

    /**
     * Pins the chart as an answer for the signed in person: its pinned answer's {@code href} and board, as a
     * map, or the reason it could not be pinned, as text.
     */
    private Object pin(McpSyncRequestContext requestContext, String chartType, String title, List<String> labels,
            List<ChartSeries> series) {
        Object found = requestContext == null ? null : requestContext.transportContext().get(ActingAs.MCP_ACTOR);
        if (!(found instanceof Actor actor)) {
            return "nobody is signed in to Armature on this connection.";
        }
        String gadgetType = GADGET_TYPES.get(chartType);
        Map<String, Object> properties = new LinkedHashMap<>(library.newGadget(gadgetType, title, Map.of()));
        properties.put("dataSource", Map.of("@type", "StaticJsonSource", "value", rows(chartType, labels, series)));
        try {
            return ActingAs.actor(actor, () -> {
                Answer answer = answers.answer(actor, title, new AnswerGadget(gadgetType, title, properties));
                PinnedAnswer pinned = pinnedAnswers.pin(actor, answer.id(), null);
                String boardTitle = boards.board(actor, pinned.boardId()).details().title();
                return Map.of("href", PinnedAnswerRepresentations.href(pinned.id()),
                        "board", Map.of("id", pinned.boardId(), "title", boardTitle));
            });
        } catch (ProblemException refused) {
            return refused.detail();
        }
    }

    /**
     * The chart's data as its gadget element reads it: {@code [{name, value}]} from the first series for
     * bar and pie charts, and {@code [{name, series: [{name, value}]}]} for an area chart's series.
     */
    static List<Map<String, Object>> rows(String chartType, List<String> labels, List<ChartSeries> series) {
        if (!chartType.equals("area")) {
            return points(labels, series.isEmpty() ? List.of() : series.getFirst().values());
        }
        return series.stream().map(line -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", line.name());
            row.put("series", points(labels, line.values()));
            return row;
        }).toList();
    }

    private static List<Map<String, Object>> points(List<String> labels, List<Double> values) {
        List<Map<String, Object>> points = new ArrayList<>();
        for (int i = 0; i < labels.size() && values != null && i < values.size(); i++) {
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("name", labels.get(i));
            point.put("value", values.get(i));
            points.add(point);
        }
        return points;
    }

    // Defaults to CHAT_RESPONSE - the client not supporting elicitation, the user
    // declining/cancelling, or a malformed reply are all treated the same way: show
    // it here rather than assume the more consequential dashboard placement.
    private Presentation choosePresentation(McpSyncRequestContext requestContext, String title) {
        if (requestContext == null || !requestContext.elicitEnabled()) {
            return Presentation.CHAT_RESPONSE;
        }
        StructuredElicitResult<ChartPresentationChoice> result = requestContext.elicit(
                spec -> spec.message("Where should the \"" + title + "\" chart go - pinned to your Armature "
                        + "dashboard as a gadget, or just shown here in this conversation?"),
                ChartPresentationChoice.class
        );
        if (result.action() != ElicitResult.Action.ACCEPT || result.structuredContent() == null
                || result.structuredContent().presentation() == null) {
            return Presentation.CHAT_RESPONSE;
        }
        return result.structuredContent().presentation();
    }

    @McpResource(
            uri = RESOURCE_URI,
            name = "charts-app",
            title = "Charts app",
            description = "Interactive HTML view rendering present_chart's result as a bar, area, or pie chart.",
            mimeType = "text/html;profile=mcp-app"
    )
    public String chartsResource() throws IOException {
        return new ClassPathResource(RESOURCE_CLASSPATH_PATH).getContentAsString(StandardCharsets.UTF_8);
    }

    private static List<Map<String, Object>> toSeriesMaps(List<ChartSeries> series) {
        return series.stream()
                .map(s -> {
                    Map<String, Object> seriesMap = new LinkedHashMap<>();
                    seriesMap.put("name", s.name());
                    seriesMap.put("values", s.values());
                    return seriesMap;
                })
                .toList();
    }
}
