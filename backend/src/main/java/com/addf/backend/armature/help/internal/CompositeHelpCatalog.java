package com.addf.backend.armature.help.internal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.help.HelpCatalog;
import com.addf.backend.armature.help.HelpPage;
import com.addf.backend.armature.help.HelpPageProvider;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * The help catalog as everyone reads it (SPEC-INC-06, 06b): the repository's own pages, the developer guide in the
 * section {@code developer} (SPEC-INC-18, 18a), and the pages capabilities contribute in the section
 * {@code capabilities}.
 *
 * <h2>Pattern</h2>
 * Composite: it answers {@link HelpCatalog}'s questions by asking its parts, so the help controller, the
 * assistant's {@code search_help}, and the MCP help resources treat one catalog and many alike.
 *
 * <h2>Principle</h2>
 * Liskov substitution: a part and the whole answer the same way, so nothing that reads help changed.
 *
 * <h2>Why here</h2>
 * The plan's second {@code HelpCatalog} implementation (port catalog: repo markdown, capability contributed
 * help, Composite, INC-01 and INC-06).
 *
 * <h2>How to extend</h2>
 * Another source of pages is another {@link HelpPageProvider} bean; this class does not change.
 *
 * <h2>See also</h2>
 * {@link ClasspathHelpCatalog}, {@code docs/patterns/composite.md}.
 */
@Primary
@Component
@DesignPattern(pattern = Pattern.COMPOSITE, role = "Composite", doc = "docs/patterns/composite.md")
@SolidPrinciple(value = Principle.LISKOV_SUBSTITUTION, note = "Answers as one catalog, whatever its parts.")
public class CompositeHelpCatalog implements HelpCatalog {

    private final ClasspathHelpCatalog repository;
    private final DeveloperGuideCatalog developerGuide;
    private final List<HelpPageProvider> providers;

    public CompositeHelpCatalog(ClasspathHelpCatalog repository, DeveloperGuideCatalog developerGuide,
            List<HelpPageProvider> providers) {
        this.repository = repository;
        this.developerGuide = developerGuide;
        this.providers = providers;
    }

    @Override
    public Optional<HelpPage> page(String section, String slug) {
        if (DeveloperGuideCatalog.SECTION.equals(section)) {
            return developerGuide.page(slug);
        }
        if (!HelpPageProvider.SECTION.equals(section)) {
            return repository.page(section, slug);
        }
        return contributed().stream().filter(page -> page.slug().equals(slug)).findFirst();
    }

    @Override
    public List<HelpPage> pages() {
        List<HelpPage> pages = new ArrayList<>(repository.pages());
        pages.addAll(developerGuide.pagesInOrder());
        pages.addAll(contributed());
        pages.sort(Comparator.comparing(HelpPage::section).thenComparing(HelpPage::slug));
        return pages;
    }

    private List<HelpPage> contributed() {
        return providers.stream().flatMap(provider -> provider.helpPages().stream())
                .filter(page -> HelpPageProvider.SECTION.equals(page.section())).toList();
    }
}
