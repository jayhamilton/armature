package com.addf.backend.armature.capability;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.datasource.GadgetDataLinks;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.mcpclient.McpConnections;
import com.addf.backend.armature.mcpclient.McpResource;
import com.addf.backend.armature.mcpclient.McpServerUnavailableException;
import com.addf.backend.armature.mcpclient.McpTool;
import com.addf.backend.armature.mcpclient.McpToolResult;
import com.addf.backend.armature.problem.NotPermittedException;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Gadgets drawn by a capability's own MCP App (SPEC-INC-07, 07c; ADR-0030). A placed gadget whose source is the
 * app's tool ({@code McpToolSource} marked {@code app}) offers {@code arm:app} on its data; following it answers the
 * app's view, its HTML with a content security policy put first, and what the capability's trust level lets the view
 * do. A view's tool calls come back through {@link #callTool}, which allows only what that level allows.
 *
 * <p>What each level allows (spec decision 3):
 * <ul>
 * <li>{@code untrusted}: draw its tool result, resize, log; no tool calls, no network beyond its own HTML;</li>
 * <li>{@code limited}: also call its own server's read only tools that the manifest's tools filter includes, and
 * reach the origins both its resource ({@code _meta.ui.csp}) and the manifest ({@code app.origins}) name;</li>
 * <li>{@code trusted}: also call included tools that change things, for people who may change the board, and ask to
 * open https links on those origins.</li>
 * </ul>
 */
@Component
public class CapabilityApps implements GadgetDataLinks {

    /** The methods a view may send at every level: the handshake, size changes, logging, and ping. */
    static final List<String> UNTRUSTED_METHODS = List.of("ui/initialize", "ui/notifications/initialized",
            "ui/notifications/size-changed", "notifications/message", "ping");

    private final CapabilityRegistry registry;
    private final BoardService boards;
    private final McpConnections connections;

    public CapabilityApps(CapabilityRegistry registry, BoardService boards, McpConnections connections) {
        this.registry = registry;
        this.boards = boards;
        this.connections = connections;
    }

    /**
     * An app ready to show.
     *
     * @param html the view's HTML, with the content security policy first
     * @param origins the origins the view may reach, already narrowed by the trust level
     * @param allowedMethods the JSON-RPC methods the host should pass on from the view
     */
    public record App(String gadgetId, String capability, Trust trust, String server, String tool, String resourceUri,
            String html, String csp, List<String> origins, List<String> allowedMethods) {
    }

    /** The source of a gadget drawn by an app, as it was placed. */
    private record AppSource(String capability, String server, String tool) {
    }

    @Override
    public Map<String, Object> links(Actor actor, BoardService.PlacedGadget placed, JsonNode value) {
        if (appSource(placed) == null) {
            return Map.of();
        }
        return Map.of("arm:app", Map.of("href", href(placed.gadget().id()), "title", "The app that draws this gadget"));
    }

    /** The app that draws this gadget, for anyone who may read its board. */
    public App app(Actor actor, String gadgetId) {
        BoardService.PlacedGadget placed = boards.gadgetInstance(actor, gadgetId);
        AppSource source = requireApp(placed);
        Capability capability = live(source.capability());
        String address = address(capability, source.server());
        String resourceUri = connections.tools(address).stream().filter(tool -> tool.name().equals(source.tool()))
                .findFirst().map(McpTool::appResource).orElseThrow(() -> new McpServerUnavailableException("The tool '"
                        + source.tool() + "' of the MCP server '" + source.server() + "' no longer ships an MCP App."));
        McpResource resource = connections.read(address, resourceUri);
        Trust trust = capability.manifest().trustLevel();
        List<String> origins = origins(trust, resource.meta(), declaredOrigins(capability, source));
        String csp = csp(origins);
        return new App(gadgetId, capability.id(), trust, source.server(), source.tool(), resourceUri,
                withPolicy(resource.text(), csp), csp, origins, allowedMethods(trust));
    }

    /**
     * Calls a tool for a gadget's view, when the capability's trust level allows it (ADR-0030).
     *
     * @param name the tool's name as its server knows it
     * @throws ProblemException {@code app-tool-not-allowed} when the view may not call it
     */
    public McpToolResult callTool(Actor actor, String gadgetId, String name, Map<String, Object> arguments) {
        BoardService.PlacedGadget placed = boards.gadgetInstance(actor, gadgetId);
        AppSource source = requireApp(placed);
        Capability capability = live(source.capability());
        Trust trust = capability.manifest().trustLevel();
        if (!trust.atLeast(Trust.LIMITED)) {
            throw notAllowed("The capability '" + capability.id() + "' is untrusted, so its apps may call no tools.");
        }
        String address = address(capability, source.server());
        McpTool tool = connections.tools(address).stream().filter(each -> each.name().equals(name)).findFirst()
                .orElseThrow(() -> notAllowed("The MCP server '" + source.server() + "' has no tool '" + name + "'."));
        List<CapabilityManifest.ToolFilter> filters = capability.manifest().contributes().tools().stream()
                .filter(filter -> filter.server().equals(source.server())).toList();
        if (filters.stream().noneMatch(filter -> filter.includes(name))) {
            throw notAllowed("The capability's tools filter leaves out '" + name + "'.");
        }
        if (!tool.readOnly()) {
            if (!trust.atLeast(Trust.TRUSTED)) {
                throw notAllowed("The tool '" + name + "' changes things, and the capability '" + capability.id()
                        + "' is " + trust.value() + ", so its apps may call only tools that read.");
            }
            if (!boards.permits(actor, Permission.BOARD_EDIT, placed.board())) {
                throw NotPermittedException.missing(Permission.BOARD_EDIT.code(), "board", placed.board().id());
            }
        }
        return connections.call(address, name, arguments);
    }

    /** {@code /gadgetInstance/{id}/app}. */
    public static String href(String gadgetId) {
        return "/gadgetInstance/" + gadgetId + "/app";
    }

    /** The JSON-RPC methods a view may send at a trust level; the host refuses every other. */
    static List<String> allowedMethods(Trust trust) {
        List<String> methods = new ArrayList<>(UNTRUSTED_METHODS);
        if (trust.atLeast(Trust.LIMITED)) {
            methods.add("tools/call");
        }
        if (trust.atLeast(Trust.TRUSTED)) {
            methods.add("ui/open-link");
        }
        return List.copyOf(methods);
    }

    /**
     * The origins a view may reach (the origin allowlist): none when untrusted; otherwise those both its resource's
     * {@code _meta.ui.csp} ({@code connectDomains}, {@code resourceDomains}) and the manifest's {@code app.origins}
     * name, so neither the service nor the manifest alone can open the view to the network.
     */
    static List<String> origins(Trust trust, JsonNode resourceMeta, List<String> declared) {
        if (!trust.atLeast(Trust.LIMITED) || declared.isEmpty()) {
            return List.of();
        }
        Set<String> asked = new LinkedHashSet<>();
        JsonNode policy = resourceMeta.path("ui").path("csp");
        for (String member : List.of("connectDomains", "resourceDomains")) {
            policy.path(member).forEach(origin -> {
                if (origin.isString()) {
                    asked.add(normalized(origin.asString()));
                }
            });
        }
        return declared.stream().map(CapabilityApps::normalized).filter(asked::contains).distinct().toList();
    }

    /**
     * The content security policy for a view: nothing from anywhere ({@code default-src 'none'}), inline scripts and
     * styles and {@code data:} or {@code blob:} images, fonts, and media from the view itself, and the allowed
     * origins for each kind; no frames, objects, forms, or base URL. The iframe's sandbox already gives the view an
     * opaque origin and no popups or top navigation.
     */
    static String csp(List<String> origins) {
        String allowed = origins.isEmpty() ? "" : " " + String.join(" ", origins);
        return "default-src 'none'; script-src 'unsafe-inline' data: blob:" + allowed
                + "; style-src 'unsafe-inline' data:" + allowed
                + "; img-src data: blob:" + allowed
                + "; font-src data:" + allowed
                + "; media-src data: blob:" + allowed
                + "; connect-src" + (origins.isEmpty() ? " 'none'" : allowed)
                + "; frame-src 'none'; object-src 'none'; base-uri 'none'; form-action 'none'";
    }

    /**
     * The view's HTML with the policy as its first element: right after a leading doctype, before anything the view
     * wrote, so no script of the view runs before the policy applies.
     */
    static String withPolicy(String html, String csp) {
        String meta = "<meta http-equiv=\"Content-Security-Policy\" content=\"" + csp.replace("\"", "&quot;") + "\">";
        String text = html == null ? "" : html;
        String leading = text.stripLeading();
        if (leading.toLowerCase(Locale.ROOT).startsWith("<!doctype")) {
            int end = leading.indexOf('>');
            if (end > 0) {
                return leading.substring(0, end + 1) + "\n" + meta + leading.substring(end + 1);
            }
        }
        return meta + "\n" + text;
    }

    private static String normalized(String origin) {
        String lower = origin.strip().toLowerCase(Locale.ROOT);
        return lower.endsWith("/") ? lower.substring(0, lower.length() - 1) : lower;
    }

    private Capability live(String capabilityId) {
        Capability capability = registry.find(capabilityId)
                .orElseThrow(() -> new CapabilityUnavailableException(capabilityId, "is not registered", false));
        if (!capability.contributes()) {
            throw new CapabilityUnavailableException(capabilityId, "contributes nothing now", true);
        }
        Capability activated = registry.activateIfInactive(capabilityId);
        if (!activated.contributes()) {
            throw new CapabilityUnavailableException(capabilityId, "could not be activated", true);
        }
        return activated;
    }

    private static String address(Capability capability, String server) {
        return capability.manifest().contributes().mcpServer(server).map(CapabilityManifest.McpServer::url)
                .orElseThrow(() -> new CapabilityUnavailableException(capability.id(), "no longer declares the MCP "
                        + "server '" + server + "'", true));
    }

    private static List<String> declaredOrigins(Capability capability, AppSource source) {
        return capability.manifest().contributes().gadgets().stream()
                .filter(gadget -> gadget.app() != null && gadget.app().server().equals(source.server())
                        && gadget.app().tool().equals(source.tool()))
                .findFirst().map(gadget -> gadget.app().origins()).orElse(List.of());
    }

    private static AppSource requireApp(BoardService.PlacedGadget placed) {
        AppSource source = appSource(placed);
        if (source == null) {
            throw new ResourceNotFoundException("app of gadget instance", placed.gadget().id());
        }
        return source;
    }

    private static AppSource appSource(BoardService.PlacedGadget placed) {
        Object dataSource = placed.gadget().properties().get("dataSource");
        if (!(dataSource instanceof Map<?, ?> source) || !McpToolSource.TYPE.equals(source.get("@type"))
                || !Boolean.TRUE.equals(source.get(CapabilityContributions.APP_MEMBER))) {
            return null;
        }
        Object capability = source.get(CapabilityContributions.CAPABILITY_MEMBER);
        Object server = source.get("server");
        Object tool = source.get("tool");
        return capability instanceof String c && server instanceof String s && tool instanceof String t
                ? new AppSource(c, s, t) : null;
    }

    private static ProblemException notAllowed(String detail) {
        return new ProblemException(ProblemType.APP_TOOL_NOT_ALLOWED, detail);
    }

    /** The result as an MCP {@code CallToolResult}, which the host hands the view unchanged. */
    public static Map<String, Object> callToolResult(McpToolResult result) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("content", result.content());
        if (result.structured() != null) {
            body.put("structuredContent", result.structured());
        }
        body.put("isError", result.error());
        return body;
    }
}
