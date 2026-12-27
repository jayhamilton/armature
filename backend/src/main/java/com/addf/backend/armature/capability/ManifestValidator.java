package com.addf.backend.armature.capability;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;

import com.addf.backend.armature.problem.FieldProblem;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Checks a manifest before anything is stored (SPEC-INC-06, 06a, decision 3): its members and their types,
 * id patterns, semver, that every reference inside it (a menu's command, a gadget's data source, a request's
 * endpoint, a gadget's help page) is declared, known menu locations and activation events, and that every
 * {@code when} clause parses. It returns every problem at once, each with a JSON Pointer, so the person
 * fixing a manifest sees the whole list.
 *
 * <p>The members it knows ({@link #MEMBERS}) are the schema's
 * ({@code contracts/capabilities/capability-manifest.v1.schema.json}); {@code ManifestSchemaTest} keeps them
 * equal. An unknown member is refused, so a typo is found at registration rather than silently ignored.
 */
@Component
public class ManifestValidator {

    static final Pattern ID = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");
    static final Pattern TYPE_NAME = Pattern.compile("[A-Z][A-Za-z0-9]*");
    static final Pattern SETTING = Pattern.compile("[a-z][A-Za-z0-9]*(\\.[a-z][A-Za-z0-9]*)*");
    static final Pattern WORD = Pattern.compile("[A-Za-z0-9][A-Za-z0-9-]*");
    static final Pattern PREFIX = Pattern.compile("[A-Za-z][A-Za-z0-9_]*");
    static final Pattern ORIGIN = Pattern.compile("https?://[A-Za-z0-9.-]+(:[0-9]{1,5})?");
    /** An event type: dotted lower case words, such as {@code connection.degraded} or {@code dev.armature.board.published}. */
    static final Pattern EVENT_TYPE = Pattern.compile("[a-z][a-z0-9-]*(\\.[a-z][a-z0-9-]*)+");

    /** The members a short manifest may have (SPEC-INC-07, decision 2): the rest comes from its MCP server. */
    static final Set<String> SHORT_MEMBERS = Set.of("@type", "id", "mcpServer", "trust", "displayName", "description",
            "activationEvents");

    /** The menu locations a command can be placed at (the contribution point catalog). */
    public static final Set<String> MENU_LOCATIONS = Set.of("gadget/header");

    /** Controls a setting may use: the dynamic form's controls that hold one plain value. */
    static final Set<String> SETTING_CONTROLS = Set.of("textbox", "textarea", "number", "checkbox", "dropdown", "section");

    /** Every member each object of the manifest may have, keyed by the object's kind. */
    static final Map<String, Set<String>> MEMBERS = members();

    private static Map<String, Set<String>> members() {
        Map<String, Set<String>> members = new LinkedHashMap<>();
        members.put("manifest", Set.of("@type", "id", "publisher", "version", "displayName", "description", "engines",
                "activationEvents", "capabilityDependencies", "trust", "mcpServer", "contributes"));
        members.put("engines", Set.of("armature"));
        members.put("contributes", Set.of("endpoints", "mcpServers", "tools", "agents", "dataSources", "gadgets",
                "commands", "menus", "configuration", "help", "events", "skills"));
        members.put("skill", Set.of("name", "words", "markdown", "path"));
        members.put("event", Set.of("type", "title", "description", "schema", "affects", "hub"));
        members.put("hub", Set.of("endpoint", "path"));
        members.put("endpoint", Set.of("id", "name", "address", "description", "health"));
        members.put("mcpServer", Set.of("id", "name", "url", "description"));
        members.put("toolFilter", Set.of("server", "prefix", "include", "exclude"));
        members.put("agent", Set.of("id", "name", "card", "description"));
        members.put("app", Set.of("server", "tool", "arguments", "origins"));
        members.put("dataSource", Set.of("id", "title", "description", "gadgetType", "values", "source"));
        members.put("gadget", Set.of("@type", "@baseType", "title", "subtitle", "description", "semanticTypes",
                "dataSource", "values", "help", "icon", "app"));
        members.put("command", Set.of("command", "title", "request"));
        members.put("request", Set.of("method", "endpoint", "path", "body"));
        members.put("menuItem", Set.of("command", "when", "group"));
        members.put("configuration", Set.of("title", "properties"));
        members.put("setting", Set.of("key", "label", "controlType", "value", "required", "order", "options", "schema"));
        members.put("option", Set.of("key", "value"));
        members.put("help", Set.of("slug", "title", "markdown", "path"));
        return Map.copyOf(members);
    }

    /**
     * Every problem with this manifest, or none.
     *
     * @param pathsAllowed whether a help page may name a {@code path} instead of carrying its markdown: true
     *        only for manifests read from a capability folder (decision 12)
     */
    public List<FieldProblem> problems(JsonNode manifest, boolean pathsAllowed) {
        Check check = new Check();
        if (manifest == null || !manifest.isObject()) {
            check.add("", "a manifest is a JSON object.");
            return check.problems;
        }
        check.members(manifest, "", "manifest");
        String type = check.requiredString(manifest, "", "@type");
        if (type != null && !type.equals("CapabilityManifest")) {
            check.add("/@type", "must be CapabilityManifest.");
        }
        String id = check.matching(manifest, "", "id", ID, true, "lower case words joined by single dashes, such as fiber-insights");
        check.requiredString(manifest, "", "publisher");
        String version = check.requiredString(manifest, "", "version");
        if (version != null && SemanticVersion.parse(version).isEmpty()) {
            check.add("/version", "must be a semantic version such as 1.2.0.");
        }
        check.requiredString(manifest, "", "displayName");
        check.optionalString(manifest, "", "description");
        JsonNode engines = check.requiredObject(manifest, "", "engines", "engines");
        if (engines != null) {
            String range = check.requiredString(engines, "/engines", "armature");
            if (range != null && SemverRange.parse(range).isEmpty()) {
                check.add("/engines/armature", "must be a version range such as ^1.0.0.");
            }
        }
        check.strings(manifest, "", "activationEvents", (pointer, event) -> activationEvent(check, pointer, event));
        trust(check, manifest);
        if (manifest.has("mcpServer")) {
            check.add("/mcpServer", "belongs only in a short manifest, which has nothing but id, mcpServer, trust, "
                    + "displayName, description, and activationEvents; declare the server in contributes.mcpServers.");
        }
        check.strings(manifest, "", "capabilityDependencies", (pointer, dependency) -> {
            if (!ID.matcher(dependency).matches()) {
                check.add(pointer, "must be a capability id.");
            } else if (dependency.equals(id)) {
                check.add(pointer, "a capability cannot depend on itself.");
            }
        });
        JsonNode contributes = check.optionalObject(manifest, "", "contributes", "contributes");
        if (contributes != null) {
            contributions(check, contributes, id, pathsAllowed);
            skills(check, contributes, manifest.path("trust").asString(""), pathsAllowed);
        }
        return check.problems;
    }

    /** Whether a document is a short manifest, to be expanded from its MCP server before it is checked whole. */
    public static boolean isShort(JsonNode document) {
        return document != null && document.isObject() && document.has("mcpServer");
    }

    /**
     * Every problem with a short manifest (SPEC-INC-07, decision 2), before its server is read: only the members a
     * short manifest may have, an id, the server's address, and the optional trust level, names, and activation
     * events, which win over what the server says.
     */
    public List<FieldProblem> shortProblems(JsonNode manifest) {
        Check check = new Check();
        for (Map.Entry<String, JsonNode> member : manifest.properties()) {
            if (!SHORT_MEMBERS.contains(member.getKey())) {
                check.add("/" + escape(member.getKey()), "is not a member of a short manifest, which has only "
                        + "id, mcpServer, trust, displayName, description, and activationEvents; write a full manifest "
                        + "to say more.");
            }
        }
        String type = check.optionalString(manifest, "", "@type");
        if (type != null && !type.equals("CapabilityManifest")) {
            check.add("/@type", "must be CapabilityManifest.");
        }
        check.matching(manifest, "", "id", ID, true, "lower case words joined by single dashes, such as fiber-insights");
        address(check, manifest, "", "mcpServer");
        trust(check, manifest);
        check.optionalString(manifest, "", "displayName");
        check.optionalString(manifest, "", "description");
        check.strings(manifest, "", "activationEvents", (pointer, event) -> activationEvent(check, pointer, event));
        return check.problems;
    }

    private static void trust(Check check, JsonNode manifest) {
        String trust = check.optionalString(manifest, "", "trust");
        if (trust != null && Trust.parse(trust).isEmpty()) {
            check.add("/trust", "must be untrusted, limited, or trusted.");
        }
    }

    /** An MCP server's address: this backend's own path, or an http or https address. */
    private static void address(Check check, JsonNode node, String at, String member) {
        String value = check.requiredString(node, at, member);
        if (value != null && !(value.startsWith("/") && !value.startsWith("//")) && !value.matches("https?://.+")) {
            check.add(at + "/" + member, "must be an http or https address, or a path on this Armature starting with /.");
        }
    }

    private void contributions(Check check, JsonNode contributes, String capabilityId, boolean pathsAllowed) {
        String at = "/contributes";
        Set<String> endpoints = check.ids(contributes, at, "endpoints", "endpoint", "id", ID, (pointer, endpoint) -> {
            check.requiredString(endpoint, pointer, "address");
            check.optionalString(endpoint, pointer, "name");
            check.optionalString(endpoint, pointer, "description");
            path(check, endpoint, pointer, "health", false);
        });
        Set<String> servers = check.ids(contributes, at, "mcpServers", "mcpServer", "id", ID, (pointer, server) -> {
            address(check, server, pointer, "url");
            check.optionalString(server, pointer, "name");
            check.optionalString(server, pointer, "description");
        });
        Set<String> agents = check.ids(contributes, at, "agents", "agent", "id", ID, (pointer, agent) -> {
            address(check, agent, pointer, "card");
            check.optionalString(agent, pointer, "name");
            check.optionalString(agent, pointer, "description");
        });
        check.each(contributes.get("tools"), at + "/tools", true, (pointer, filter) -> {
            check.members(filter, pointer, "toolFilter");
            reference(check, filter, pointer, "server", servers, "MCP server");
            if (!filter.has("server")) {
                check.add(pointer + "/server", "is required.");
            }
            check.matching(filter, pointer, "prefix", PREFIX, false, "a name of letters, digits, and _, such as outage_map");
            check.strings(filter, pointer, "include", (p, tool) -> { });
            check.strings(filter, pointer, "exclude", (p, tool) -> { });
        });
        Set<String> help = check.ids(contributes, at, "help", "help", "slug", ID, (pointer, page) -> {
            check.requiredString(page, pointer, "title");
            markdown(check, page, pointer, pathsAllowed);
        });
        check.ids(contributes, at, "events", "event", "type", EVENT_TYPE, (pointer, event) -> {
            check.requiredString(event, pointer, "title");
            check.optionalString(event, pointer, "description");
            JsonNode schema = check.optionalObject(event, pointer, "schema", null);
            if (schema != null) {
                try {
                    EventSchemas.compile(schema);
                } catch (RuntimeException broken) {
                    check.add(pointer + "/schema", "is not a JSON Schema Armature can use: " + broken.getMessage());
                }
            }
            check.strings(event, pointer, "affects", (affectsAt, endpoint) -> {
                if (!endpoints.contains(endpoint)) {
                    check.add(affectsAt, "names no endpoint this manifest contributes.");
                }
            });
            JsonNode hub = check.optionalObject(event, pointer, "hub", "hub");
            if (hub != null) {
                reference(check, hub, pointer + "/hub", "endpoint", endpoints, "endpoint");
                if (!hub.has("endpoint")) {
                    check.add(pointer + "/hub/endpoint", "is required.");
                }
                path(check, hub, pointer + "/hub", "path", false);
            }
        });
        Set<String> dataSources = check.ids(contributes, at, "dataSources", "dataSource", "id", ID, (pointer, view) -> {
            check.requiredString(view, pointer, "title");
            check.requiredString(view, pointer, "description");
            check.matching(view, pointer, "gadgetType", TYPE_NAME, true, "a gadget type such as StatisticComponent");
            check.optionalObject(view, pointer, "values", null);
            JsonNode source = check.requiredObject(view, pointer, "source", null);
            if (source != null) {
                check.requiredString(source, pointer + "/source", "@type");
                if (source.has("server") || "McpToolSource".equals(source.path("@type").asString(""))) {
                    reference(check, source, pointer + "/source", "server", servers, "MCP server");
                    check.requiredString(source, pointer + "/source", "server");
                    check.requiredString(source, pointer + "/source", "tool");
                    check.optionalObject(source, pointer + "/source", "arguments", null);
                }
                if (source.has("agent") || "A2aSkillSource".equals(source.path("@type").asString(""))) {
                    reference(check, source, pointer + "/source", "agent", agents, "peer agent");
                    check.requiredString(source, pointer + "/source", "agent");
                    check.requiredString(source, pointer + "/source", "skill");
                    check.optionalObject(source, pointer + "/source", "input", null);
                }
                JsonNode endpoint = source.get("endpoint");
                if (endpoint != null) {
                    String endpointId = endpoint.path("id").isString() ? endpoint.path("id").asString() : null;
                    if (endpointId == null) {
                        check.add(pointer + "/source/endpoint/id", "is required.");
                    } else if (!endpoints.contains(endpointId)) {
                        check.add(pointer + "/source/endpoint/id", "names no endpoint this manifest contributes.");
                    }
                }
            }
        });
        check.ids(contributes, at, "gadgets", "gadget", "@type", TYPE_NAME, (pointer, gadget) -> {
            boolean drawnByApp = gadget.has("app");
            if (drawnByApp == gadget.has("@baseType")) {
                check.add(pointer, "give either @baseType (a built in gadget type) or app (an MCP App), not both.");
            }
            check.matching(gadget, pointer, "@baseType", TYPE_NAME, false, "a built in gadget type such as TableComponent");
            JsonNode app = check.optionalObject(gadget, pointer, "app", "app");
            if (app != null) {
                String appAt = pointer + "/app";
                reference(check, app, appAt, "server", servers, "MCP server");
                check.requiredString(app, appAt, "server");
                check.requiredString(app, appAt, "tool");
                check.optionalObject(app, appAt, "arguments", null);
                check.strings(app, appAt, "origins", (originAt, origin) -> {
                    if (!ORIGIN.matcher(origin).matches()) {
                        check.add(originAt, "must be an origin such as https://tiles.example.org, with no path.");
                    }
                });
            }
            check.requiredString(gadget, pointer, "title");
            check.optionalString(gadget, pointer, "subtitle");
            check.requiredString(gadget, pointer, "description");
            check.optionalString(gadget, pointer, "icon");
            check.strings(gadget, pointer, "semanticTypes", (p, value) -> { });
            check.optionalObject(gadget, pointer, "values", null);
            reference(check, gadget, pointer, "dataSource", dataSources, "data source");
            reference(check, gadget, pointer, "help", help, "help page");
        });
        Set<String> commands = check.ids(contributes, at, "commands", "command", "command", null, (pointer, command) -> {
            check.requiredString(command, pointer, "title");
            JsonNode request = check.requiredObject(command, pointer, "request", "request");
            if (request != null) {
                String requestAt = pointer + "/request";
                String method = check.requiredString(request, requestAt, "method");
                if (method != null && !List.of("POST", "PUT", "PATCH").contains(method)) {
                    check.add(requestAt + "/method", "must be POST, PUT, or PATCH: a command changes something.");
                }
                reference(check, request, requestAt, "endpoint", endpoints, "endpoint");
                if (!request.has("endpoint")) {
                    check.add(requestAt + "/endpoint", "is required.");
                }
                path(check, request, requestAt, "path", true);
            }
        });
        commandNames(check, contributes, capabilityId);
        JsonNode menus = check.optionalObject(contributes, at, "menus", null);
        if (menus != null) {
            for (Map.Entry<String, JsonNode> location : menus.properties()) {
                String locationAt = at + "/menus/" + escape(location.getKey());
                if (!MENU_LOCATIONS.contains(location.getKey())) {
                    check.add(locationAt, "is not a menu location; use one of " + MENU_LOCATIONS + ".");
                    continue;
                }
                check.each(location.getValue(), locationAt, (pointer, item) -> {
                    check.members(item, pointer, "menuItem");
                    reference(check, item, pointer, "command", commands, "command");
                    if (!item.has("command")) {
                        check.add(pointer + "/command", "is required.");
                    }
                    check.optionalString(item, pointer, "group");
                    String when = check.optionalString(item, pointer, "when");
                    if (when != null) {
                        try {
                            WhenClause.parse(when);
                        } catch (WhenClause.InvalidClauseException broken) {
                            check.add(pointer + "/when", "cannot be read: " + broken.getMessage());
                        }
                    }
                });
            }
        }
        JsonNode configuration = check.optionalObject(contributes, at, "configuration", "configuration");
        if (configuration != null) {
            check.requiredString(configuration, at + "/configuration", "title");
            settings(check, configuration, at + "/configuration");
        }
    }

    /** A help page's or a skill's text: inline, or in a capability folder a path to a file beside the manifest. */
    private static void markdown(Check check, JsonNode page, String pointer, boolean pathsAllowed) {
        boolean inline = page.has("markdown");
        boolean file = page.has("path");
        if (inline == file) {
            check.add(pointer, pathsAllowed ? "give the page as markdown or as a path, not both."
                    : "give the page as markdown.");
        } else if (inline) {
            check.requiredString(page, pointer, "markdown");
        } else if (!pathsAllowed) {
            check.add(pointer + "/path", "inline the page with markdown: a path is read only from a capability folder.");
        } else {
            String pagePath = check.requiredString(page, pointer, "path");
            if (pagePath != null && (pagePath.startsWith("/") || pagePath.contains(".."))) {
                check.add(pointer + "/path", "must be a path inside the capability folder.");
            }
        }
    }

    /** The skills (SPEC-INC-13, 13c): only from a trusted capability, because they are text the assistant follows. */
    private static void skills(Check check, JsonNode contributes, String trust, boolean pathsAllowed) {
        String at = "/contributes";
        check.ids(contributes, at, "skills", "skill", "name", ID, (pointer, skill) -> {
            check.strings(skill, pointer, "words", (wordAt, word) -> {
                if (!WORD.matcher(word).matches()) {
                    check.add(wordAt, "must be one word, such as outage.");
                }
            });
            if (skill.path("words").isEmpty()) {
                check.add(pointer + "/words", "is required: the words of a request that calls for the skill.");
            }
            markdown(check, skill, pointer, pathsAllowed);
            if (skill.path("markdown").isString()) {
                SkillDocument.of(skill.get("markdown").asString()).problems(skill.path("name").asString(""))
                        .forEach(problem -> check.add(pointer + "/markdown", problem));
            }
        });
        if (contributes.path("skills").isArray() && !contributes.get("skills").isEmpty()
                && !Trust.TRUSTED.value().equals(trust)) {
            check.add(at + "/skills", "only a trusted capability can give the assistant skills; set trust to trusted, "
                    + "or leave them out.");
        }
    }

    private void settings(Check check, JsonNode configuration, String at) {
        JsonNode properties = configuration.get("properties");
        if (properties == null || !properties.isArray()) {
            check.add(at + "/properties", "is required, a list of settings.");
            return;
        }
        Set<String> keys = new HashSet<>();
        check.each(properties, at + "/properties", (pointer, setting) -> {
            check.members(setting, pointer, "setting");
            String key = check.matching(setting, pointer, "key", SETTING, true, "words joined by dots, such as fiber.ticketSeverity");
            if (key != null && !keys.add(key)) {
                check.add(pointer + "/key", "is used by another setting.");
            }
            check.requiredString(setting, pointer, "label");
            String control = check.requiredString(setting, pointer, "controlType");
            if (control != null && !SETTING_CONTROLS.contains(control)) {
                check.add(pointer + "/controlType", "must be one of " + SETTING_CONTROLS + ".");
            }
            if (setting.has("options")) {
                check.each(setting.get("options"), pointer + "/options", (optionAt, option) -> {
                    check.members(option, optionAt, "option");
                    check.requiredString(option, optionAt, "key");
                    check.requiredString(option, optionAt, "value");
                });
            } else if ("dropdown".equals(control)) {
                check.add(pointer + "/options", "a dropdown needs options.");
            }
            JsonNode schema = setting.get("schema");
            if (schema != null && !List.of("string", "number", "boolean").contains(schema.path("type").asString(""))) {
                check.add(pointer + "/schema/type", "must be string, number, or boolean.");
            }
        });
    }

    /** Commands are named {@code <capability>.<name>}, so two capabilities' commands never collide. */
    private static void commandNames(Check check, JsonNode contributes, String capabilityId) {
        JsonNode commands = contributes.get("commands");
        if (commands == null || !commands.isArray() || capabilityId == null) {
            return;
        }
        for (int i = 0; i < commands.size(); i++) {
            String name = commands.get(i).path("command").asString("");
            if (!name.isEmpty() && !name.matches(Pattern.quote(capabilityId) + "\\.[a-z][A-Za-z0-9]*")) {
                check.add("/contributes/commands/" + i + "/command", "must be " + capabilityId + ".<name>, such as "
                        + capabilityId + ".openTicket.");
            }
        }
    }

    private static void activationEvent(Check check, String pointer, String event) {
        boolean known = event.equals("onStartup") || event.equals("onBoardOpen") || event.equals("onAsk")
                || prefixed(event, "onAsk:", WORD) || prefixed(event, "onDataSource:", ID)
                || prefixed(event, "onCommand:", Pattern.compile("[a-z0-9-]+\\.[a-z][A-Za-z0-9]*"))
                || prefixed(event, "onEvent:", EVENT_TYPE);
        if (event.startsWith("onCustomerService:")) {
            check.add(pointer, "onCustomerService is not supported yet: nothing tells Armature which services a "
                    + "customer has. Use onBoardOpen or onAsk instead.");
        } else if (!known) {
            check.add(pointer, "is not an activation event; use onStartup, onBoardOpen, onAsk, onAsk:<word>, "
                    + "onDataSource:<id>, onCommand:<command>, or onEvent:<type>.");
        }
    }

    private static boolean prefixed(String event, String prefix, Pattern rest) {
        return event.startsWith(prefix) && rest.matcher(event.substring(prefix.length())).matches();
    }

    private static void reference(Check check, JsonNode node, String at, String member, Set<String> declared, String what) {
        String value = check.optionalString(node, at, member);
        if (value != null && !declared.contains(value)) {
            check.add(at + "/" + member, "names no " + what + " this manifest contributes.");
        }
    }

    private static void path(Check check, JsonNode node, String at, String member, boolean required) {
        String value = required ? check.requiredString(node, at, member) : check.optionalString(node, at, member);
        if (value != null && (!value.startsWith("/") || value.contains(".."))) {
            check.add(at + "/" + member, "must be a path starting with /.");
        }
    }

    /** A JSON Pointer reference token (RFC 6901): {@code ~} as {@code ~0}, {@code /} as {@code ~1}. */
    static String escape(String token) {
        return token.replace("~", "~0").replace("/", "~1");
    }

    /** Collects problems while walking the manifest. */
    private static final class Check {

        final List<FieldProblem> problems = new ArrayList<>();

        void add(String pointer, String detail) {
            problems.add(new FieldProblem(pointer.isEmpty() ? "/" : pointer, detail));
        }

        void members(JsonNode node, String at, String kind) {
            if (!node.isObject()) {
                add(at, "must be an object.");
                return;
            }
            for (Map.Entry<String, JsonNode> member : node.properties()) {
                if (!MEMBERS.get(kind).contains(member.getKey())) {
                    add(at + "/" + escape(member.getKey()), "is not a member of " + kind + ".");
                }
            }
        }

        String requiredString(JsonNode node, String at, String member) {
            if (!node.has(member)) {
                add(at + "/" + escape(member), "is required.");
                return null;
            }
            return optionalString(node, at, member);
        }

        String optionalString(JsonNode node, String at, String member) {
            JsonNode value = node.get(member);
            if (value == null || value.isNull()) {
                return null;
            }
            if (!value.isString() || value.asString().isBlank()) {
                add(at + "/" + escape(member), "must be text.");
                return null;
            }
            return value.asString();
        }

        String matching(JsonNode node, String at, String member, Pattern pattern, boolean required, String example) {
            String value = required ? requiredString(node, at, member) : optionalString(node, at, member);
            if (value != null && !pattern.matcher(value).matches()) {
                add(at + "/" + escape(member), "must be " + example + ".");
                return null;
            }
            return value;
        }

        JsonNode requiredObject(JsonNode node, String at, String member, String kind) {
            if (!node.has(member)) {
                add(at + "/" + escape(member), "is required.");
                return null;
            }
            return optionalObject(node, at, member, kind);
        }

        /** The member, when it is an object; its own members are checked when {@code kind} is given. */
        JsonNode optionalObject(JsonNode node, String at, String member, String kind) {
            JsonNode value = node.get(member);
            if (value == null || value.isNull()) {
                return null;
            }
            if (!value.isObject()) {
                add(at + "/" + escape(member), "must be an object.");
                return null;
            }
            if (kind != null) {
                members(value, at + "/" + escape(member), kind);
            }
            return value;
        }

        void strings(JsonNode node, String at, String member, BiConsumer<String, String> each) {
            JsonNode list = node.get(member);
            if (list == null || list.isNull()) {
                return;
            }
            if (!list.isArray()) {
                add(at + "/" + member, "must be a list.");
                return;
            }
            for (int i = 0; i < list.size(); i++) {
                JsonNode item = list.get(i);
                if (!item.isString() || item.asString().isBlank()) {
                    add(at + "/" + member + "/" + i, "must be text.");
                } else {
                    each.accept(at + "/" + member + "/" + i, item.asString());
                }
            }
        }

        /** {@link #each(JsonNode, String, BiConsumer)} for a list that may be left out. */
        void each(JsonNode list, String at, boolean optional, BiConsumer<String, JsonNode> each) {
            if (optional && (list == null || list.isNull())) {
                return;
            }
            each(list, at, each);
        }

        void each(JsonNode list, String at, BiConsumer<String, JsonNode> each) {
            if (list == null || !list.isArray()) {
                add(at, "must be a list.");
                return;
            }
            for (int i = 0; i < list.size(); i++) {
                JsonNode item = list.get(i);
                if (!item.isObject()) {
                    add(at + "/" + i, "must be an object.");
                } else {
                    each.accept(at + "/" + i, item);
                }
            }
        }

        /**
         * A list of objects of one kind, each identified by {@code idMember}; checks members, the id's pattern
         * and uniqueness, then hands each item on. Answers the ids declared.
         */
        Set<String> ids(JsonNode node, String at, String member, String kind, String idMember, Pattern pattern,
                BiConsumer<String, JsonNode> rest) {
            Set<String> ids = new LinkedHashSet<>();
            JsonNode list = node.get(member);
            if (list == null || list.isNull()) {
                return ids;
            }
            each(list, at + "/" + member, (pointer, item) -> {
                members(item, pointer, kind);
                String id = pattern == null ? requiredString(item, pointer, idMember)
                        : matching(item, pointer, idMember, pattern, true,
                                pattern == ID ? "lower case words joined by single dashes"
                                        : pattern == EVENT_TYPE ? "dotted lower case words, such as connection.degraded"
                                        : "a name such as ConnectionHealthGadget");
                if (id != null && !ids.add(id)) {
                    add(pointer + "/" + escape(idMember), "is used twice in this manifest.");
                }
                rest.accept(pointer, item);
            });
            return ids;
        }
    }
}
