package design.inherent.lootr_styled.profile;

import design.inherent.lootr_styled.ResourceId;
import design.inherent.lootr_styled.resources.JsonDocuments;
import java.util.Set;

/** Requested identities are persisted by the file owner, never rewritten by fallback. */
public record ClientSettings(
    boolean enabled, ResourceId models, ResourceId artwork, Fresh fresh, PotTextures potTextures) {
  public static final ResourceId DEFAULT = ResourceId.parse("lootr_styled:default");
  public static final ResourceId VANILLA = ResourceId.parse("lootr_styled:vanilla");
  public static final ClientSettings DEFAULTS =
      new ClientSettings(true, DEFAULT, DEFAULT, Fresh.AUTO, PotTextures.AUTO);
  public static final String STARTER =
      """
      {
        "format": 1,
        "enabled": true,
        "models": "lootr_styled:default",
        "artwork": "lootr_styled:default",
        "freshObjects": "AUTO",
        "potTextures": "AUTO"
      }
      """;

  public ClientSettings {
    java.util.Objects.requireNonNull(models);
    java.util.Objects.requireNonNull(artwork);
    java.util.Objects.requireNonNull(fresh);
    java.util.Objects.requireNonNull(potTextures);
  }

  public ClientSettings(boolean enabled, ResourceId models, ResourceId artwork, Fresh fresh) {
    this(enabled, models, artwork, fresh, PotTextures.AUTO);
  }

  public static ClientSettings parse(byte[] bytes) {
    if (bytes.length > 16384) throw new IllegalArgumentException("Settings exceed 16 KiB");
    var json = JsonDocuments.object(bytes);
    if (!Set.of("format", "enabled", "models", "artwork", "freshObjects", "potTextures")
            .containsAll(json.keySet())
        || !json.has("format")
        || !json.get("format").toString().equals("1")) {
      throw new IllegalArgumentException("Unsupported settings format or field");
    }
    boolean enabled = DEFAULTS.enabled();
    if (json.has("enabled")) {
      if (!json.get("enabled").isJsonPrimitive()
          || !json.getAsJsonPrimitive("enabled").isBoolean()) {
        throw new IllegalArgumentException("enabled must be boolean");
      }
      enabled = json.get("enabled").getAsBoolean();
    }
    return new ClientSettings(
        enabled,
        json.has("models") ? ResourceId.parse(string(json, "models")) : DEFAULTS.models(),
        json.has("artwork") ? ResourceId.parse(string(json, "artwork")) : DEFAULTS.artwork(),
        json.has("freshObjects") ? Fresh.read(string(json, "freshObjects")) : DEFAULTS.fresh(),
        json.has("potTextures")
            ? PotTextures.valueOf(string(json, "potTextures"))
            : DEFAULTS.potTextures());
  }

  private static String string(com.google.gson.JsonObject json, String field) {
    var value = json.get(field);
    if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
      throw new IllegalArgumentException(field + " must be a string");
    }
    return value.getAsString();
  }

  public String toJson() {
    var json = new com.google.gson.JsonObject();
    json.addProperty("format", 1);
    json.addProperty("enabled", enabled);
    json.addProperty("models", models.toString());
    json.addProperty("artwork", artwork.toString());
    json.addProperty("freshObjects", fresh.name());
    json.addProperty("potTextures", potTextures.name());
    return new com.google.gson.GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create()
            .toJson(json)
        + "\n";
  }

  public enum Fresh {
    AUTO,
    OFF;

    /** Known legacy spelling only; this does not introduce another offered mode. */
    public static Fresh read(String value) {
      return value.equals("ON") ? AUTO : valueOf(value);
    }
  }

  public enum PotTextures {
    AUTO,
    OFF
  }
}
