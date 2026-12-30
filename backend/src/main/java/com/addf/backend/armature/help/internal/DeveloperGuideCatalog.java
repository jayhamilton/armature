package com.addf.backend.armature.help.internal;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import com.addf.backend.armature.help.HelpPage;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * The developer guide as help pages in the section {@code developer} (SPEC-INC-18, 18a), from
 * {@code classpath:help-developer/}, where the build copies {@code docs/developer}. Its pages sit in folders
 * ({@code extend/write-a-capability.md}); each is served by its file name, which is unique in the guide, and keeps its
 * place on the guides site in the front matter as {@code path} ({@code developer/extend/write-a-capability}). MDX is
 * read as plain markdown ({@link MdxText}); the shared snippets are part of the pages that use them, not pages.
 */
@SecondaryAdapter
@Component
public class DeveloperGuideCatalog {

    public static final String SECTION = "developer";
    private static final String ROOT = "help-developer/";
    private static final Pattern SLUG = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    private volatile Map<String, HelpPage> pages;

    public Optional<HelpPage> page(String slug) {
        return SLUG.matcher(slug).matches() ? Optional.ofNullable(pages().get(slug)) : Optional.empty();
    }

    public List<HelpPage> pagesInOrder() {
        List<HelpPage> list = new ArrayList<>(pages().values());
        list.sort(Comparator.comparing(HelpPage::slug));
        return list;
    }

    private Map<String, HelpPage> pages() {
        Map<String, HelpPage> read = pages;
        if (read == null) {
            read = read();
            pages = read;
        }
        return read;
    }

    private static Map<String, HelpPage> read() {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Map<String, String> files = new LinkedHashMap<>();
        try {
            for (String pattern : List.of("classpath*:" + ROOT + "**/*.md", "classpath*:" + ROOT + "**/*.mdx")) {
                for (Resource resource : resolver.getResources(pattern)) {
                    String url = resource.getURL().toString();
                    files.put(url.substring(url.lastIndexOf(ROOT) + ROOT.length()), text(resource));
                }
            }
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
        Map<String, HelpPage> pages = new LinkedHashMap<>();
        files.forEach((path, markdown) -> {
            if (path.startsWith("_") || path.contains("/_")) {
                return;
            }
            String file = path.substring(path.lastIndexOf('/') + 1);
            String slug = file.substring(0, file.lastIndexOf('.'));
            String body = MdxText.toMarkdown(HelpPageText.body(markdown),
                    imported -> files.get(normalize(path, imported)));
            String frontMatter = HelpPageText.frontMatter(markdown);
            String sitePath = siteSlug(frontMatter).orElse(path.substring(0, path.lastIndexOf('.')));
            String withPath = frontMatter.isEmpty() ? "---\npath: " + SECTION + "/" + sitePath + "\n---\n"
                    : frontMatter.substring(0, frontMatter.length() - "---\n".length())
                            + "path: " + SECTION + "/" + sitePath + "\n---\n";
            HelpPage page = HelpPage.parse(SECTION, slug, withPath + body);
            if (pages.putIfAbsent(slug, page) != null) {
                throw new IllegalStateException("Two developer guide pages are named " + file);
            }
        });
        return pages;
    }

    /** A page's own {@code slug} front matter, as the site uses it: {@code /} is the guide's start. */
    private static Optional<String> siteSlug(String frontMatter) {
        for (String line : frontMatter.split("\n")) {
            if (line.startsWith("slug:")) {
                String value = line.substring("slug:".length()).strip();
                return Optional.of(value.equals("/") ? "" : value.replaceFirst("^/", ""));
            }
        }
        return Optional.empty();
    }

    /** {@code extend/a.mdx} importing {@code ../_snippets/b.mdx} reads {@code _snippets/b.mdx}. */
    static String normalize(String from, String imported) {
        List<String> parts = new ArrayList<>(List.of(from.split("/")));
        parts.removeLast();
        for (String part : imported.split("/")) {
            if (part.equals("..")) {
                if (!parts.isEmpty()) {
                    parts.removeLast();
                }
            } else if (!part.equals(".") && !part.isEmpty()) {
                parts.add(part);
            }
        }
        return String.join("/", parts);
    }

    private static String text(Resource resource) throws IOException {
        try (InputStream in = resource.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
