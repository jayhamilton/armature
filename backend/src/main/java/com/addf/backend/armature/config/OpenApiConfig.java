package com.addf.backend.armature.config;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.BooleanSchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springdoc.core.customizers.GlobalOperationCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.method.HandlerMethod;
import tools.jackson.databind.JsonNode;

/**
 * The OpenAPI description of Armature's REST API, served at {@code /openapi} and committed as
 * {@code contracts/openapi/armature.openapi.yaml}, where {@code OpenApiContractTest} keeps the two equal.
 *
 * <p>springdoc reads the controllers; the customizers here add what the code says in ways springdoc cannot
 * read, so every operation is described the same way:</p>
 * <ul>
 *   <li>every operation can answer with an RFC 9457 problem (ADR-0019), described once as {@code Problem};</li>
 *   <li>a TMF 630 query ({@code fields}, filters, {@code sort}, {@code offset}, {@code limit}) arrives in the
 *       code as one map of parameters; it is described as the parameters it really is, and a list answers
 *       {@code 206} with its count headers when more remain;</li>
 *   <li>a body or answer typed as a JSON tree is any JSON object, not the tree's Java properties;</li>
 *   <li>{@code Content-Type} is a request header, not a parameter, and an answer about a versioned resource
 *       carries its {@code ETag};</li>
 *   <li>each operation id is the handler's name and its resource ({@code listBoard}, {@code patchBoardRow}),
 *       stable across builds, so generated clients keep their method names;</li>
 *   <li>paths, schemas, and tags are written in a stable order, so the committed file changes only when the
 *       API does.</li>
 * </ul>
 * Who may call what (the security schemes) is added by the {@code identity} module, which owns that answer.
 * The demo services under {@code /demo} stand in for outside systems, so they are left out of the description.
 */
@Configuration
public class OpenApiConfig {

    static final String PROBLEM = "Problem";
    static final String PROBLEM_JSON = "application/problem+json";
    private static final String PARAMETERS = "#/components/parameters/";
    static final String JSON_PATCH = "JsonPatch";
    static final String MERGE_PATCH = "MergePatch";
    static final String HAL_LINKS = "HalLinks";

    static {
        // A JSON tree in a signature means "any JSON value": a patch document, a selected representation.
        SpringDocUtils.getConfig().replaceWithSchema(JsonNode.class, new ObjectSchema()
                .description("Any JSON object."));
    }

    @Bean
    public OpenAPI armatureOpenApi(@Value("${info.app.version}") String appVersion) {
        return new OpenAPI()
                .info(new Info()
                        .title("Armature API")
                        .description("""
                                The REST API of Armature, a runtime for interfaces that are described rather than \
                                built: boards of gadgets, the assistant's answers and the pinned answers that keep \
                                them current, capabilities and their commands, events, channels, and people.

                                Resources follow TMF 630 (id, href, @type, fields, filtering, sort, offset and limit, \
                                both PATCH media types). Each representation carries plain HAL `_links`, and a link \
                                appears only when the resource's state and the caller's permissions allow it, so a \
                                client offers what the links offer. Changes send back, in If-Match, the ETag the \
                                read returned. Every error is an RFC 9457 problem whose `type` names a page in the \
                                user guide.

                                The same platform also speaks MCP at `/mcp`, A2A at `/a2a` (its agent card at \
                                `/.well-known/agent-card.json`), AG-UI at `/api/agent/chat`, and server sent events \
                                at `/eventStream`. The developer guide explains each surface.""")
                        .version(appVersion)
                        .contact(new Contact().name("Armature").url("https://github.com/jayhamilton/armature")))
                .servers(List.of(new Server().url("/").description("The deployment that serves this description")))
                .components(new Components()
                        .addSchemas(PROBLEM, problemSchema())
                        .addResponses(PROBLEM, new ApiResponse().description("""
                                A problem (RFC 9457). Its `type` names a page in the user guide; `_links.help` \
                                points at this deployment's copy of that page.""")
                                .content(new Content().addMediaType(PROBLEM_JSON, new MediaType()
                                        .schema(new Schema<>().$ref("#/components/schemas/" + PROBLEM)))))
                        .addParameters("fields", query("fields", """
                                Comma separated attributes to return; id, href, and @type are always returned. \
                                `none` returns only those.""", new StringSchema()))
                        .addParameters("sort", query("sort",
                                "Comma separated attributes to sort by; a leading `-` sorts that one descending.",
                                new StringSchema()))
                        .addParameters("offset", query("offset", "How many matching resources to skip.",
                                new IntegerSchema().minimum(BigDecimal.ZERO)._default(0)))
                        .addParameters("limit", query("limit", "The most resources to return.",
                                new IntegerSchema().minimum(BigDecimal.ZERO).maximum(BigDecimal.valueOf(100))
                                        ._default(20)))
                        .addParameters("filter", new Parameter().in("query").name("filter").required(false)
                                .description("""
                                        Every other query parameter filters, TMF 630 style: `state=published` \
                                        (equals), `state=draft,published` (either), and `lastUpdate.gt=`, `.gte=`, \
                                        `.lt=`, `.lte=`, `.ne=` (compare). A dotted name is a path into the \
                                        resource (`board.id=7`). Several filters must all match.""")
                                .style(Parameter.StyleEnum.FORM).explode(true)
                                .schema(new ObjectSchema().additionalProperties(new StringSchema()))));
    }

    /** What every operation shares, applied after springdoc has read each handler. */
    @Bean
    GlobalOperationCustomizer armatureOperationConventions() {
        return (operation, handler) -> {
            String resource = handler.getBeanType().getSimpleName().replaceFirst("Controller$", "");
            operation.setOperationId(handler.getMethod().getName() + resource);
            answersNoContent(operation, handler);
            if (operation.getParameters() != null) {
                operation.getParameters().forEach(parameter -> choices(parameter, handler));
                boolean tmfQuery = operation.getParameters().stream().anyMatch(OpenApiConfig::isQueryMap);
                operation.getParameters().removeIf(parameter -> isQueryMap(parameter)
                        || "header".equals(parameter.getIn())
                                && HttpHeaders.CONTENT_TYPE.equalsIgnoreCase(parameter.getName()));
                if (operation.getParameters().isEmpty()) {
                    operation.setParameters(null);
                }
                if (tmfQuery) {
                    addTmfQuery(operation, returnsList(handler));
                }
            }
            return operation;
        };
    }

    /** What the whole description shares, applied once every operation is in it. */
    @Bean
    GlobalOpenApiCustomizer armatureDescriptionConventions() {
        return openApi -> {
            if (openApi.getPaths() != null) {
                openApi.getPaths().values().forEach(item -> item.readOperations().forEach(operation -> {
                    patchBodies(operation);
                    if (operation.getRequestBody() != null) {
                        rawJson(operation.getRequestBody().getContent());
                    }
                    if (operation.getResponses() == null) {
                        return;
                    }
                    operation.getResponses().values().forEach(response -> rawJson(response.getContent()));
                    operation.getResponses().forEach((status, response) -> {
                        if ("201".equals(status)) {
                            response.addHeaderObject(HttpHeaders.LOCATION, new Header()
                                    .description("Where the new resource is.").schema(new StringSchema()));
                        }
                        if (status.startsWith("2") && versioned(operation)) {
                            response.addHeaderObject(HttpHeaders.ETAG, new Header()
                                    .description("The resource's version; send it back in If-Match to change it.")
                                    .schema(new StringSchema()));
                        }
                    });
                    ApiResponse problem = new ApiResponse().$ref("#/components/responses/" + PROBLEM);
                    operation.getResponses().addApiResponse("4XX", problem);
                    operation.getResponses().addApiResponse("5XX", problem);
                }));
            }
            if (openApi.getPaths() != null) {
                openApi.getPaths().forEach((path, item) -> namedRepresentation(openApi, path, item));
            }
            if (openApi.getComponents() != null && openApi.getComponents().getSchemas() != null) {
                openApi.getComponents().addSchemas(HAL_LINKS, halLinks());
                openApi.getComponents().addSchemas(JSON_PATCH, new ArraySchema().description("A JSON Patch (RFC 6902).")
                                .items(new ObjectSchema()
                                        .addProperty("op", new StringSchema()._enum(List.of("add", "remove", "replace",
                                                "move", "copy", "test")))
                                        .addProperty("path", new StringSchema().description("A JSON Pointer."))
                                        .addProperty("from", new StringSchema().description("A JSON Pointer."))
                                        .addProperty("value", new Schema<>().description("Any JSON value."))
                                        .required(List.of("op", "path"))));
                openApi.getComponents().addSchemas(MERGE_PATCH, new ObjectSchema().description(
                                "A JSON Merge Patch (RFC 7396): the members to change; null removes one."));
                openApi.getComponents().getSchemas().forEach((name, schema) -> {
                    if (!name.equals(HAL_LINKS) && !name.equals(PROBLEM) && schema.getProperties() != null
                            && schema.getProperties().containsKey("_links")) {
                        schema.getProperties().put("_links", new Schema<>().$ref("#/components/schemas/" + HAL_LINKS));
                    }
                });
            }
            if (openApi.getTags() != null) {
                openApi.setTags(openApi.getTags().stream().sorted(Comparator.comparing(Tag::getName)).toList());
            }
        };
    }

    /**
     * A read that answers with the fields selected ({@code JsonNode} in the code) answers with the same
     * representation that its resource's other operations name, so the description names it too: a single read
     * borrows from a change on the same path, a list from the operations on its member path.
     */
    private static void namedRepresentation(OpenAPI openApi, String path, PathItem item) {
        Operation get = item.getGet();
        if (get == null || get.getResponses() == null) {
            return;
        }
        for (String status : List.of("200", "206")) {
            ApiResponse response = get.getResponses().get(status);
            MediaType json = response == null || response.getContent() == null ? null
                    : response.getContent().get(org.springframework.http.MediaType.APPLICATION_JSON_VALUE);
            if (json == null || json.getSchema() == null) {
                continue;
            }
            Schema<?> schema = json.getSchema();
            if (anyObject(schema)) {
                named(item).ifPresent(ref -> json.setSchema(new Schema<>().$ref(ref)));
            } else if (schema.getItems() != null && anyObject(schema.getItems())) {
                PathItem member = memberPath(openApi, path);
                Optional<String> ref = member == null ? Optional.empty() : named(member);
                ref.ifPresent(name -> json.setSchema(new ArraySchema().items(new Schema<>().$ref(name))));
            }
        }
    }

    private static boolean anyObject(Schema<?> schema) {
        return schema.get$ref() == null && schema.getProperties() == null
                && "Any JSON object.".equals(schema.getDescription());
    }

    /** The representation a path's change operations answer with, if they name one. */
    private static Optional<String> named(PathItem item) {
        return Stream.of(item.getPatch(), item.getPut(), item.getPost())
                .filter(operation -> operation != null && operation.getResponses() != null)
                .flatMap(operation -> operation.getResponses().values().stream())
                .filter(response -> response.getContent() != null)
                .flatMap(response -> response.getContent().values().stream())
                .map(MediaType::getSchema)
                .filter(schema -> schema != null && schema.get$ref() != null)
                .map(Schema::get$ref)
                .findFirst();
    }

    /** The member path of a collection path: the one path that adds a single variable segment to it. */
    private static PathItem memberPath(OpenAPI openApi, String path) {
        return openApi.getPaths().entrySet().stream()
                .filter(entry -> entry.getKey().matches(java.util.regex.Pattern.quote(path) + "/\\{[^/}]+}"))
                .map(Map.Entry::getValue)
                .findFirst().orElse(null);
    }

    /** A handler that answers {@code ResponseEntity<Void>} answers 204 (every one in Armature does). */
    private static void answersNoContent(Operation operation, HandlerMethod handler) {
        boolean none = handler.getMethod().getGenericReturnType().getTypeName()
                .equals(ResponseEntity.class.getName() + "<java.lang.Void>");
        if (none && operation.getResponses() != null && operation.getResponses().get("200") != null) {
            ApiResponse ok = operation.getResponses().remove("200");
            operation.getResponses().addApiResponse("204", ok.description("Done; there is nothing to return.")
                    .content(null));
        }
    }

    /**
     * A path variable whose mapping lists its values (a pattern such as publish|lock) takes only those, so the
     * description lists them; springdoc drops the pattern.
     */
    private static void choices(Parameter parameter, HandlerMethod handler) {
        if (!"path".equals(parameter.getIn()) || parameter.getSchema() == null) {
            return;
        }
        RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(handler.getMethod(), RequestMapping.class);
        if (mapping == null) {
            return;
        }
        java.util.regex.Pattern variable = java.util.regex.Pattern.compile(
                "\\{" + java.util.regex.Pattern.quote(parameter.getName()) + ":([A-Za-z|-]+)}");
        Stream.concat(Stream.of(mapping.path()), Stream.of(mapping.value()))
                .map(variable::matcher)
                .filter(java.util.regex.Matcher::find)
                .findFirst()
                .ifPresent(found -> parameter.setSchema(new StringSchema()
                        ._enum(List.of(found.group(1).split("\\|")))));
    }

    /**
     * A handler that reads or writes JSON as text (it parses the A2A JSON-RPC itself, for one) still sends JSON:
     * the description says a JSON object, not a string.
     */
    private static void rawJson(Content content) {
        MediaType json = content == null ? null : content.get(org.springframework.http.MediaType.APPLICATION_JSON_VALUE);
        if (json != null && json.getSchema() != null && json.getSchema().get$ref() == null
                && json.getSchema().getFormat() == null && "string".equals(type(json.getSchema()))) {
            json.setSchema(new ObjectSchema().description("A JSON document; the operation's description says which."));
        }
    }

    private static String type(Schema<?> schema) {
        if (schema.getType() != null) {
            return schema.getType();
        }
        return schema.getTypes() == null || schema.getTypes().size() != 1 ? null : schema.getTypes().iterator().next();
    }

    /** A PATCH body is a JSON Patch or a JSON Merge Patch, as its media type says (TMF 630). */
    private static void patchBodies(Operation operation) {
        if (operation.getRequestBody() == null || operation.getRequestBody().getContent() == null) {
            return;
        }
        operation.getRequestBody().getContent().forEach((type, media) -> {
            if (type.equals("application/json-patch+json")) {
                media.setSchema(new Schema<>().$ref("#/components/schemas/" + JSON_PATCH));
            } else if (type.equals("application/merge-patch+json")) {
                media.setSchema(new Schema<>().$ref("#/components/schemas/" + MERGE_PATCH));
            }
        });
    }

    /** An operation on a versioned resource: it takes If-Match, or says that it answers with an ETag. */
    private static boolean versioned(Operation operation) {
        boolean ifMatch = operation.getParameters() != null && operation.getParameters().stream()
                .anyMatch(parameter -> "header".equals(parameter.getIn())
                        && HttpHeaders.IF_MATCH.equalsIgnoreCase(parameter.getName()));
        return ifMatch || operation.getDescription() != null && operation.getDescription().contains("ETag");
    }

    private static boolean returnsList(HandlerMethod handler) {
        return handler.getMethod().getGenericReturnType().getTypeName().contains("java.util.List<");
    }

    private static boolean isQueryMap(Parameter parameter) {
        return "query".equals(parameter.getIn()) && parameter.getSchema() != null
                && parameter.getSchema().get$ref() != null
                && parameter.getSchema().get$ref().contains("MultiValueMap");
    }

    private static void addTmfQuery(Operation operation, boolean list) {
        operation.addParametersItem(new Parameter().$ref(PARAMETERS + "fields"));
        if (!list) {
            return;
        }
        for (String name : List.of("sort", "offset", "limit", "filter")) {
            operation.addParametersItem(new Parameter().$ref(PARAMETERS + name));
        }
        ApiResponse ok = operation.getResponses() == null ? null : operation.getResponses().get("200");
        if (ok == null) {
            return;
        }
        ok.addHeaderObject("X-Total-Count", countHeader("How many resources match the query."));
        ok.addHeaderObject("X-Result-Count", countHeader("How many resources this answer holds."));
        operation.getResponses().addApiResponse("206", new ApiResponse()
                .description("One page of the matching resources; more remain past it (TMF 630).")
                .addHeaderObject("X-Total-Count", countHeader("How many resources match the query."))
                .addHeaderObject("X-Result-Count", countHeader("How many resources this answer holds."))
                .content(ok.getContent()));
    }

    private static Header countHeader(String description) {
        return new Header().description(description).schema(new IntegerSchema());
    }

    private static Parameter query(String name, String description, Schema<?> schema) {
        return new Parameter().in("query").name(name).description(description).required(false).schema(schema);
    }

    /** Plain HAL links, as every representation carries them (ADR-0004). */
    private static Schema<?> halLinks() {
        return new ObjectSchema().description("""
                Plain HAL links, by relation (`self`, `arm:publish`, ...). A link is present only when the resource's \
                state and the caller's permissions allow it; the developer guide describes each relation.""")
                .additionalProperties(new ObjectSchema()
                        .addProperty("href", new StringSchema().format("uri-reference"))
                        .addProperty("title", new StringSchema())
                        .addProperty("type", new StringSchema())
                        .addProperty("templated", new BooleanSchema())
                        .required(List.of("href")));
    }

    /** The one error body Armature returns ({@code ProblemBuilder} in the problem module). */
    private static Schema<?> problemSchema() {
        Schema<Object> link = new ObjectSchema().addProperty("href", new StringSchema().format("uri-reference"));
        return new ObjectSchema()
                .description("An RFC 9457 problem. Every `type` has a page in the user guide at that very URI.")
                .addProperty("type", new StringSchema().format("uri")
                        .example("https://jayhamilton.github.io/armature/problems/board-version-conflict"))
                .addProperty("title", new StringSchema())
                .addProperty("status", new IntegerSchema())
                .addProperty("detail", new StringSchema())
                .addProperty("instance", new StringSchema().format("uri-reference"))
                .addProperty("code", new StringSchema().description("Armature's stable code for the problem type."))
                .addProperty("traceId", new StringSchema())
                .addProperty("errors", new ArraySchema().items(new ObjectSchema()
                        .addProperty("pointer", new StringSchema().description("A JSON Pointer into the request."))
                        .addProperty("detail", new StringSchema())))
                .addProperty("_links", new ObjectSchema()
                        .description("`help` always; other links help the client recover, such as `current`.")
                        .addProperty("help", link)
                        .additionalProperties(link))
                .required(List.of("type", "title", "status", "code", "_links"));
    }
}
