package design.inherent.lootr_styled.client;

import design.inherent.reform.owner.OwnerContext;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** One startup reconciliation, separate from deliberate resource reloads. */
final class StyleStartup {
  record Publication(StyleApplication.Publication resources, boolean complete, boolean failed) {}

  private final OwnerContext context;
  private final StyleApplication.SourceReader source;
  private final Supplier<Optional<Publication>> publication;
  private final Consumer<StyleApplication.Publication> accept;
  private final Consumer<String> reload;

  StyleStartup(
      OwnerContext context,
      StyleApplication.SourceReader source,
      Supplier<Optional<Publication>> publication,
      Consumer<StyleApplication.Publication> accept,
      Consumer<String> reload) {
    this.context = context;
    this.source = source;
    this.publication = publication;
    this.accept = accept;
    this.reload = reload;
  }

  private Optional<String> expected = Optional.empty();
  private boolean initialized;
  private boolean checking;
  private boolean finished;

  void ready(Optional<String> revision) {
    context.requireOwner();
    if (initialized) return;
    initialized = true;
    expected = revision;
    if (revision.isEmpty()) finished = true;
  }

  void tick(boolean explicitOperation) {
    if (!context.isOpen() || finished) return;
    context.requireOwner();
    if (explicitOperation) {
      finished = true;
      return;
    }
    if (!initialized || checking) return;
    var selected = publication.get();
    if (selected.isEmpty() || !selected.orElseThrow().complete()) return;
    var initial = selected.orElseThrow();
    if (initial.failed()) {
      finished = true;
      return;
    }
    checking = true;
    context
        .onWorker(source::read)
        .whenComplete(
            (saved, error) ->
                context.onOwner(
                    () -> {
                      // One observation only: failures, replacement, and drift require explicit
                      // recovery.
                      if (finished || !context.isOpen()) return null;
                      finished = true;
                      if (error != null
                          || !saved.valid()
                          || !expected.equals(Optional.of(saved.revision()))) return null;
                      var current = publication.get();
                      if (current.isEmpty() || !current.orElseThrow().equals(initial)) return null;
                      var resources = initial.resources();
                      if (resources.qualified() && resources.revision().equals(expected))
                        accept.accept(resources);
                      else if (!resources.revision().equals(expected))
                        reload.accept(saved.revision());
                      return null;
                    }));
  }
}
