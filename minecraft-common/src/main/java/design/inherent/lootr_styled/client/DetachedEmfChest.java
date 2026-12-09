package design.inherent.lootr_styled.client;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import design.inherent.lootr_styled.ResourceId;
import design.inherent.lootr_styled.resources.ChestPreviewInputs;
import design.inherent.lootr_styled.resources.JsonDocuments;
import design.inherent.reform.owner.PolicyRefusal;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;

/**
 * Calls the optional EMF data/cuboid factories against frozen inputs. No EMF root, renderer, global
 * resource lookup, model registration, or live vanilla model is used. The animated path binds
 * declared expressions only to the detached model parts below.
 */
final class DetachedEmfChest {
  private static final String PREFIX = "traben.entity_model_features.models.";

  private DetachedEmfChest() {}

  static ModelPart prepare(ChestPreviewInputs input, ModelPart ownedNative, Runnable checkpoint) {
    checkpoint.run();
    try {
      return new Adapter(input, checkpoint, false).prepare(ownedNative);
    } catch (ReflectiveOperationException | IOException | LinkageError failed) {
      Throwable cause =
          failed instanceof InvocationTargetException invocation ? invocation.getCause() : failed;
      if (cause instanceof PolicyRefusal refused) throw refused;
      if (cause instanceof java.util.concurrent.CancellationException cancelled) throw cancelled;
      var refusal =
          new PolicyRefusal(
              "lootr_styled.preview.rig_unavailable",
              "The installed EMF adapter could not prepare this isolated chest rig");
      refusal.initCause(cause);
      throw refusal;
    } catch (RuntimeException failed) {
      if (failed instanceof PolicyRefusal
          || failed instanceof java.util.concurrent.CancellationException) throw failed;
      var refusal =
          new PolicyRefusal(
              "lootr_styled.preview.rig_unsupported",
              "The chest rig data could not be prepared without native fallback");
      refusal.initCause(failed);
      throw refusal;
    }
  }

  private static final class Adapter {
    final ChestPreviewInputs input;
    final Runnable checkpoint;
    final Gson gson = new Gson();
    final Class<?> data = Class.forName(PREFIX + "jem_objects.EMFPartData");
    final Class<?> jem = Class.forName(PREFIX + "jem_objects.EMFJemData");
    final Class<?> custom = Class.forName(PREFIX + "parts.EMFModelPartCustom");
    final Class<?> root = Class.forName(PREFIX + "parts.EMFModelPartRoot");
    final Method copy = data.getDeclaredMethod("copyFrom", data);
    final Method prepare = data.getMethod("prepare", int[].class, jem);
    final Set<ResourceId> resolving = new HashSet<>();
    final boolean animation;
    final java.util.Map<String, ModelPart> animationParts = new HashMap<>();
    final Set<String> ambiguousParts = new HashSet<>();
    final List<design.inherent.lootr_styled.resources.PreviewAnimation.Line> animationLines =
        new ArrayList<>();
    int nodes;

    Adapter(ChestPreviewInputs input, Runnable checkpoint, boolean animation)
        throws ReflectiveOperationException {
      this.animation = animation;
      this.input = input;
      this.checkpoint = checkpoint;
      if (!copy.trySetAccessible())
        throw new IllegalAccessException("EMF copyFrom is inaccessible");
    }

    ModelPart prepare(ModelPart nativeRoot) throws ReflectiveOperationException, IOException {
      var rig = input.rig().orElseThrow();
      var json = JsonDocuments.object(bytes(rig));
      var attachments = new HashMap<String, List<ModelPart>>();
      var replaced = new HashSet<String>();
      Object parent = jem.getConstructor().newInstance();
      int index = 0;
      for (var element : json.getAsJsonArray("models")) {
        checkpoint.run();
        Object part = gson.fromJson(element, data);
        resolve(part, rig, 0);
        String target = (String) data.getField("part").get(part);
        if (!Set.of("root", "bottom", "lid", "lock").contains(target))
          throw unsupported("This chest attachment has no isolated native binding: " + target);
        if (target.equals("root") && !data.getField("attach").getBoolean(part))
          throw unsupported("Replacing the root chest hierarchy is not isolated");
        if (animation) collectAnimations(part);
        prepare.invoke(part, new int[] {64, 64}, parent);
        validateTransforms(part);
        var model =
            (ModelPart)
                custom
                    .getConstructor(data, int.class, String.class, String.class, root)
                    .newInstance(
                        part,
                        index++,
                        target,
                        animation
                            ? (String) data.getField("id").get(part)
                            : "lootr_styled_preview_" + index,
                        null);
        if (animation) {
          bind(target, model);
          for (var child : NativeChestPreview.parts(model)) {
            if (!custom.isInstance(child)) continue;
            // EMFPartData.prepare in the pinned adapter prefixes exactly one EMF_.
            // The custom factory retains that generated ID; expressions use declared names.
            String id = (String) custom.getField("id").get(child);
            if (id != null && id.startsWith("EMF_")) bind(id.substring(4), child);
          }
        }
        attachments.computeIfAbsent(target, ignored -> new ArrayList<>()).add(model);
        if (!data.getField("attach").getBoolean(part)) replaced.add(target);
      }
      var children = new HashMap<String, ModelPart>();
      for (String name : List.of("bottom", "lid", "lock")) {
        var source = nativeRoot.getChild(name);
        var cubes = new ArrayList<ModelPart.Cube>();
        if (!replaced.contains(name))
          source.visit(
              new PoseStack(),
              (pose, path, cubeIndex, cube) -> {
                if (!path.isEmpty())
                  throw unsupported("The native chest attachment has unknown children");
                cubes.add(cube);
              });
        var added = new HashMap<String, ModelPart>();
        var parts = attachments.getOrDefault(name, List.of());
        for (int i = 0; i < parts.size(); i++) added.put("lootr_styled_preview_" + i, parts.get(i));
        var owned = new ModelPart(cubes, added);
        owned.loadPose(source.storePose());
        owned.setInitialPose(source.getInitialPose());
        children.put(name, owned);
      }
      var roots = attachments.getOrDefault("root", List.of());
      for (int i = 0; i < roots.size(); i++)
        children.put("lootr_styled_preview_root_" + i, roots.get(i));
      checkpoint.run();
      return new ModelPart(List.of(), children);
    }

    void bind(String name, ModelPart part) {
      if (ambiguousParts.contains(name)) return;
      var previous = animationParts.putIfAbsent(name, part);
      if (previous != null && previous != part) {
        // Duplicate decorative IDs are harmless unless an expression uses them. Remove them
        // from the admitted property domain so the evaluator refuses any such reference.
        animationParts.remove(name);
        ambiguousParts.add(name);
      }
    }

    void collectAnimations(Object part) throws ReflectiveOperationException {
      var groups = (Iterable<?>) data.getField("animations").get(part);
      if (groups != null)
        for (Object group : groups) {
          for (var entry : ((java.util.Map<?, ?>) group).entrySet()) {
            if (!(entry.getKey() instanceof String target)
                || !(entry.getValue() instanceof String expression))
              throw unsupported("The rig animation assignment is not text");
            animationLines.add(
                new design.inherent.lootr_styled.resources.PreviewAnimation.Line(
                    target, expression));
            if (animationLines.size() > 512)
              throw unsupported("The rig animation exceeds its line budget");
          }
        }
      Object single = data.getField("submodel").get(part);
      if (single != null) collectAnimations(single);
      for (Object child : (Iterable<?>) data.getField("submodels").get(part))
        collectAnimations(child);
    }

    byte[] bytes(ResourceId id) throws IOException {
      checkpoint.run();
      try (var stream =
          input
              .resources()
              .open(id)
              .orElseThrow(() -> unsupported("A frozen chest rig dependency is missing: " + id))) {
        return stream.readAllBytes();
      }
    }

    void resolve(Object part, ResourceId owner, int depth)
        throws ReflectiveOperationException, IOException {
      checkpoint.run();
      if (depth > 32 || ++nodes > 4096) throw unsupported("Chest rig expansion exceeds its budget");
      String reference = (String) data.getField("model").get(part);
      if (!reference.isEmpty()) {
        if (!reference.endsWith(".jpm") || reference.contains(":") || reference.startsWith("/"))
          throw unsupported("The chest rig dependency is not local");
        var id =
            new ResourceId(
                owner.namespace(),
                owner.path().substring(0, owner.path().lastIndexOf('/') + 1) + reference);
        if (!resolving.add(id)) throw unsupported("The chest rig dependency is cyclic");
        Object inherited = gson.fromJson(JsonDocuments.object(bytes(id)), data);
        resolve(inherited, id, depth + 1);
        copy.invoke(part, inherited);
        resolving.remove(id);
        data.getField("model").set(part, "");
      }
      String texture = (String) data.getField("texture").get(part);
      if (texture != null && !texture.isBlank())
        throw unsupported("The chest rig texture is outside the captured artwork mapping");
      String baseId = (String) data.getField("baseId").get(part);
      if (baseId != null && !baseId.isBlank())
        throw unsupported("This chest rig needs model inheritance that is not isolated");
      validateTransforms(part);
      Object single = data.getField("submodel").get(part);
      if (single != null) resolve(single, owner, depth + 1);
      for (Object child : (Iterable<?>) data.getField("submodels").get(part))
        resolve(child, owner, depth + 1);
    }

    void validateTransforms(Object part) throws ReflectiveOperationException {
      for (String field : List.of("translate", "rotate")) {
        float[] values = (float[]) data.getField(field).get(part);
        if (values == null) continue;
        if (values.length != 3) throw unsupported("The chest rig has an invalid " + field);
        for (float value : values)
          if (!Float.isFinite(value)) throw unsupported("The chest rig has a nonfinite " + field);
      }
    }
  }

  /** Captures only owned native parts and declared expressions, never an EMF animation manager. */
  static Animated animated(ChestPreviewInputs input, Runnable checkpoint) {
    try {
      var adapter = new Adapter(input, checkpoint, true);
      var root = adapter.prepare(NativeChestPreview.nativeRoot());
      if (EntityPreviewGeometry.hasVisibleGeometry(root.getChild("lid"), checkpoint)
          || EntityPreviewGeometry.hasVisibleGeometry(root.getChild("lock"), checkpoint))
        throw unsupported(
            "This animated rig retains physical lid geometry outside the isolated expression binding");
      if (adapter.animationLines.isEmpty())
        throw unsupported("This rig has no captured animation expressions");
      return new Animated(root, adapter.animationParts, adapter.animationLines);
    } catch (ReflectiveOperationException | IOException failed) {
      var refusal =
          unsupported("The installed EMF adapter could not bind isolated animation parts");
      refusal.initCause(failed);
      throw refusal;
    }
  }

  static final class Animated
      implements design.inherent.lootr_styled.resources.PreviewAnimation.Parts {
    final ModelPart root;
    final java.util.Map<String, ModelPart> parts;
    final design.inherent.lootr_styled.resources.PreviewAnimation.Session evaluator;
    private float physicalLid;
    private boolean assignedLid;

    Animated(
        ModelPart root,
        java.util.Map<String, ModelPart> parts,
        List<design.inherent.lootr_styled.resources.PreviewAnimation.Line> lines) {
      this.root = root;
      this.parts = java.util.Map.copyOf(parts);
      var properties = new HashSet<String>();
      for (String name : parts.keySet())
        for (String property :
            List.of("rx", "ry", "rz", "tx", "ty", "tz", "sx", "sy", "sz", "visible"))
          properties.add(name + "." + property);
      evaluator =
          new design.inherent.lootr_styled.resources.PreviewAnimation(lines, properties).session();
    }

    void sample(float lid, double seconds) {
      NativeChestPreview.pose(root, lid);
      physicalLid = root.getChild("lid").xRot;
      assignedLid = false;
      evaluator.sample(this, seconds);
    }

    public double get(String property) {
      if (property.equals("lid.rx") && !assignedLid) return physicalLid;
      var part = part(property);
      return switch (suffix(property)) {
        case "rx" -> part.xRot;
        case "ry" -> part.yRot;
        case "rz" -> part.zRot;
        case "tx" -> part.x;
        case "ty" -> part.y;
        case "tz" -> part.z;
        case "sx" -> part.xScale;
        case "sy" -> part.yScale;
        case "sz" -> part.zScale;
        case "visible" -> part.visible ? 1 : 0;
        default -> throw unsupported("Unsupported isolated pose property: " + property);
      };
    }

    public void set(String property, double value) {
      var part = part(property);
      float number = (float) value;
      if (!Float.isFinite(number) || Math.abs(number) > 65536)
        throw unsupported("The rig produced a pose outside the admitted native envelope");
      if (property.equals("lid.rx")) assignedLid = true;
      switch (suffix(property)) {
        case "rx" -> part.xRot = number;
        case "ry" -> part.yRot = number;
        case "rz" -> part.zRot = number;
        case "tx" -> part.x = number;
        case "ty" -> part.y = number;
        case "tz" -> part.z = number;
        case "sx" -> part.xScale = number;
        case "sy" -> part.yScale = number;
        case "sz" -> part.zScale = number;
        case "visible" -> part.visible = number != 0;
        default -> throw unsupported("Unsupported isolated pose property: " + property);
      }
    }

    private ModelPart part(String property) {
      int separator = property.lastIndexOf('.');
      var part = separator < 1 ? null : parts.get(property.substring(0, separator));
      if (part == null) throw unsupported("The animation refers to an unbound part: " + property);
      return part;
    }

    private String suffix(String property) {
      return property.substring(property.lastIndexOf('.') + 1);
    }
  }

  private static PolicyRefusal unsupported(String message) {
    return new PolicyRefusal("lootr_styled.preview.rig_unsupported", message);
  }
}
