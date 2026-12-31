package com.addf.backend.armature.board;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import com.addf.backend.armature.tmf.InvalidPatchException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * How boards, rows, and gadget instances look on the wire (TMF 630: {@code id}, {@code href},
 * {@code @type} on each), and how a patched representation is read back. Hrefs are relative to the
 * deployment, with no version in the path (ADR-0020).
 */
@Component
public class BoardRepresentations {

    public static final Set<String> BOARD_ATTRIBUTES = Set.of("id", "href", "@type", "title", "description", "icon",
            "contentWidth", "illustration", "state", "owner", "organization", "version", "creationDate", "lastUpdate", "rows", "_links");
    public static final Set<String> BOARD_EDITABLE = Set.of("title", "description", "icon", "contentWidth", "illustration");

    public static final Set<String> ROW_ATTRIBUTES = Set.of("id", "href", "@type", "structure", "columns");
    public static final Set<String> ROW_EDITABLE = Set.of("structure");

    public static final Set<String> GADGET_ATTRIBUTES = Set.of("id", "href", "@type", "@baseType", "title", "board",
            "row", "column", "order", "properties", "_links");
    public static final Set<String> GADGET_EDITABLE = Set.of("title", "row", "column", "order", "properties");

    /** A reference to another resource: TMF 630's {@code id} plus {@code href}. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Ref(String id, String href, @JsonProperty("@type") String type) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record BoardResource(String id, String href, @JsonProperty("@type") String type, String title,
            String description, String icon, String contentWidth, String illustration, String state, Ref owner, Ref organization,
            long version, Instant creationDate, Instant lastUpdate, List<RowResource> rows,
            @JsonProperty("_links") Map<String, Object> links) {

        /** The same board with its HAL links for one actor ({@link BoardLinks}). */
        public BoardResource withLinks(Map<String, Object> links) {
            return new BoardResource(id, href, type, title, description, icon, contentWidth, illustration, state, owner,
                    organization, version, creationDate, lastUpdate, rows, links);
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record RowResource(String id, String href, @JsonProperty("@type") String type, String structure,
            List<ColumnResource> columns) {
    }

    public record ColumnResource(List<Ref> gadgetInstance) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record GadgetInstanceResource(String id, String href, @JsonProperty("@type") String type,
            @JsonProperty("@baseType") String baseType, String title, Ref board, Ref row, int column, int order,
            Map<String, Object> properties, @JsonProperty("_links") Map<String, Object> links) {

        /** The same gadget instance with its HAL links for one actor ({@link BoardLinks}). */
        public GadgetInstanceResource withLinks(Map<String, Object> links) {
            return new GadgetInstanceResource(id, href, type, baseType, title, board, row, column, order, properties,
                    links);
        }
    }

    /**
     * {@code POST /board}. {@code rows} lists the layouts of the rows to start with, if any. {@code id},
     * here and on each row, is optional: a UUID the client chose (INC-01d1).
     */
    public record BoardCreate(String id, String title, String description, String icon, String contentWidth,
            String illustration, List<RowCreate> rows) {
    }

    /** {@code POST /board/{id}/row}, and the editable part of a row; {@code id} is optional, as on a board. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RowCreate(String id, String structure) {
    }

    /** {@code POST /gadgetInstance} (with an optional client chosen {@code id}), and the editable part of a gadget instance. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record GadgetInstanceWrite(String id, @JsonProperty("@type") String type, String title, Ref board, Ref row,
            Integer column, Integer order, Map<String, Object> properties) {
    }

    private final JsonMapper mapper;

    public BoardRepresentations(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public BoardResource board(Board board) {
        BoardDetails details = board.details();
        return new BoardResource(board.id(), boardHref(board.id()), "Board", details.title(), details.description(),
                details.icon(), details.contentWidth(), details.illustration(), board.state().name(), owner(board.ownership()),
                new Ref(board.ownership().organizationId(), null, "Organization"), board.version(),
                board.creationDate(), board.lastUpdate(), board.rows().stream().map(row -> row(board, row)).toList(),
                null);
    }

    public RowResource row(Board board, BoardRow row) {
        List<ColumnResource> columns = IntStream.range(0, row.layout().columnCount())
                .mapToObj(column -> new ColumnResource(board.column(row.id(), column).stream()
                        .map(gadget -> new Ref(gadget.id(), gadgetHref(gadget.id()), gadget.type()))
                        .toList()))
                .toList();
        return new RowResource(row.id(), rowHref(board.id(), row.id()), "BoardRow", row.layout().value(),
                columns);
    }

    public GadgetInstanceResource gadget(BoardService.PlacedGadget placed) {
        Board board = placed.board();
        GadgetInstance gadget = placed.gadget();
        return new GadgetInstanceResource(gadget.id(), gadgetHref(gadget.id()), gadget.type(), "GadgetInstance",
                gadget.title(), new Ref(board.id(), boardHref(board.id()), "Board"),
                new Ref(gadget.rowId(), rowHref(board.id(), gadget.rowId()), "BoardRow"), gadget.column(),
                gadget.order(), gadget.properties(), null);
    }

    public JsonNode tree(Object representation) {
        return mapper.valueToTree(representation);
    }

    /** Reads the editable part of a patched representation back into a record. */
    public <T> T readPatched(JsonNode patched, Class<T> type) {
        try {
            return mapper.treeToValue(patched, type);
        } catch (JacksonException wrongShape) {
            throw new InvalidPatchException("", "the patched resource has the wrong shape: "
                    + wrongShape.getOriginalMessage());
        }
    }

    /**
     * The person who made the board, or {@code null} (left out) for a board older than identity.
     * {@code /user/{id}} itself arrives with INC-01c2; the href is already the one it will have.
     */
    private static Ref owner(Ownership ownership) {
        return ownership.ownerId() == null ? null
                : new Ref(ownership.ownerId(), "/user/" + ownership.ownerId(), "User");
    }

    public static String boardHref(String boardId) {
        return "/board/" + boardId;
    }

    public static String rowHref(String boardId, String rowId) {
        return boardHref(boardId) + "/row/" + rowId;
    }

    public static String gadgetHref(String gadgetId) {
        return "/gadgetInstance/" + gadgetId;
    }
}
