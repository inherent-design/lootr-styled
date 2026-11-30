package design.inherent.lootr_styled.verification;

import com.google.gson.JsonObject;
import design.inherent.lootr_styled.client.ClientRuntime;
import design.inherent.lootr_styled.client.NativeUi;
import design.inherent.lootr_styled.client.StylePreferences;
import design.inherent.lootr_styled.client.StyleSettingsStore;
import design.inherent.reform.minecraft.client.ClientEditingWorkflow;
import design.inherent.reform.owner.OwnerContext;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import net.minecraft.client.gui.screens.Screen;

/** Actual product close, with one entered editor and an unopened sibling workspace. */
final class WorkflowCleanupProbe {
  private final JsonObject result = new JsonObject();
  private final Path file = ClientRuntime.configuration().root().resolve("settings.json");
  private final byte[] original = Files.readAllBytes(file);
  private final BasicFileAttributes attributes =
      Files.readAttributes(file, BasicFileAttributes.class);
  private final Screen parent = NativeUi.current();
  private final ClientEditingWorkflow first = StylePreferences.open(parent);
  private final CompletableFuture<?> opening;

  WorkflowCleanupProbe() throws Exception {
    NativeUi.open(first.screen());
    opening = WorkflowReveal.document(first, StyleSettingsStore.DEFINITION);
  }

  JsonObject tick() throws Exception {
    if (!opening.isDone()) return null;
    opening.join();
    var second = StylePreferences.open(parent);
    if (!first.isOpen() || !second.isOpen())
      throw new IllegalStateException("Two actual workflow lifetimes were not open");
    result.addProperty("firstDocumentOpened", first.documents().getFirst().opened());
    result.addProperty("siblingDocumentUnopened", !second.documents().getFirst().opened());
    Object a = wrapper(first), b = wrapper(second);
    var context = (OwnerContext) field(StylePreferences.class, null, "context");
    var workers = (ExecutorService) field(ClientRuntime.class, null, "workers");
    var operations = field(StylePreferences.class, null, "operations");
    WorkflowCloseFault.arm(first);
    Throwable failure = null;
    try {
      StylePreferences.close();
    } catch (RuntimeException | Error failed) {
      failure = failed;
    }
    result.addProperty("injected", WorkflowCloseFault.injected());
    result.addProperty("originalCauseRetained", WorkflowCloseFault.caused(failure));
    result.addProperty("failure", String.valueOf(failure));
    result.addProperty("firstWorkflowClosed", !first.isOpen());
    result.addProperty("siblingWorkflowClosed", !second.isOpen());
    result.addProperty("firstOperationScopeClosed", closed(field(a.getClass(), a, "scope")));
    result.addProperty("siblingOperationScopeClosed", closed(field(b.getClass(), b, "scope")));
    result.addProperty(
        "globalOperationScopeClosed", closed(field(operations.getClass(), operations, "scope")));
    result.addProperty("ownerContextClosed", !context.isOpen());
    result.addProperty("workerShutdownRequested", workers.isShutdown());
    var current = Files.readAttributes(file, BasicFileAttributes.class);
    result.addProperty("savedBytesUnchanged", Arrays.equals(original, Files.readAllBytes(file)));
    result.addProperty(
        "savedTimeUnchanged", attributes.lastModifiedTime().equals(current.lastModifiedTime()));
    result.addProperty(
        "savedIdentityUnchanged",
        java.util.Objects.equals(attributes.fileKey(), current.fileKey()));
    boolean complete = result.get("injected").getAsInt() == 1;
    for (String key :
        List.of(
            "firstDocumentOpened",
            "siblingDocumentUnopened",
            "originalCauseRetained",
            "firstWorkflowClosed",
            "siblingWorkflowClosed",
            "firstOperationScopeClosed",
            "siblingOperationScopeClosed",
            "globalOperationScopeClosed",
            "ownerContextClosed",
            "workerShutdownRequested",
            "savedBytesUnchanged",
            "savedTimeUnchanged",
            "savedIdentityUnchanged")) {
      complete &= result.get(key).getAsBoolean();
    }
    result.addProperty("allCleanupAttempted", complete);
    // Preserve the first result before a separate recovery/idempotence call ends the owned fixture.
    StylePreferences.close();
    result.addProperty("secondCloseCompleted", true);
    NativeUi.open(parent);
    return result;
  }

  JsonObject observations() {
    return result;
  }

  private static boolean closed(Object scope) throws Exception {
    return (boolean) field(scope.getClass(), scope, "closed");
  }

  private static Object wrapper(ClientEditingWorkflow selected) throws Exception {
    var values = (List<?>) field(StylePreferences.class, null, "workflows");
    for (var value : values) {
      if (field(value.getClass(), value, "workflow") == selected) return value;
    }
    throw new IllegalStateException("Actual workflow wrapper is missing");
  }

  private static Object field(Class<?> type, Object instance, String name) throws Exception {
    var field = type.getDeclaredField(name);
    field.setAccessible(true);
    return field.get(instance);
  }
}
