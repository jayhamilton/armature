package com.addf.backend.armature.help.internal;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import com.addf.backend.armature.help.HelpCatalog;
import com.addf.backend.armature.help.HelpPage;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * Help pages from {@code classpath:help/}, where the build copies {@code docs/help}. Section and
 * slug are checked against a strict pattern first, so a request can never read outside the catalog.
 */
@SecondaryAdapter
@Component
public class ClasspathHelpCatalog implements HelpCatalog {

    static final Set<String> SECTIONS = Set.of("problems", "gadgets", "settings", "tasks", "concepts", "relations");
    private static final Pattern SLUG = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    @Override
    public Optional<HelpPage> page(String section, String slug) {
        if (!SECTIONS.contains(section) || !SLUG.matcher(slug).matches()) {
            return Optional.empty();
        }
        ClassPathResource resource = new ClassPathResource("help/" + section + "/" + slug + ".md");
        if (!resource.exists()) {
            return Optional.empty();
        }
        try (InputStream in = resource.getInputStream()) {
            return Optional.of(HelpPage.parse(section, slug, new String(in.readAllBytes(), StandardCharsets.UTF_8)));
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }

    /** Read once: the classpath does not change while Armature runs. */
    private volatile List<HelpPage> pages;

    @Override
    public List<HelpPage> pages() {
        List<HelpPage> read = pages;
        if (read == null) {
            read = List.copyOf(read());
            pages = read;
        }
        return read;
    }

    private List<HelpPage> read() {
        List<HelpPage> pages = new ArrayList<>();
        try {
            for (Resource resource : new PathMatchingResourcePatternResolver().getResources("classpath*:help/*/*.md")) {
                String path = resource.getURL().getPath();
                String section = path.substring(0, path.lastIndexOf('/'));
                section = section.substring(section.lastIndexOf('/') + 1);
                String file = resource.getFilename();
                if (file != null) {
                    page(section, file.substring(0, file.length() - ".md".length())).ifPresent(pages::add);
                }
            }
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
        pages.sort(Comparator.comparing(HelpPage::section).thenComparing(HelpPage::slug));
        return pages;
    }
}
